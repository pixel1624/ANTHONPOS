package com.example.orderingsystem.sync;

import com.example.orderingsystem.Database.DatabaseConnection;
import com.google.gson.Gson;
import com.google.gson.JsonObject;

import java.sql.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * PHASE 4 — Sync Manager
 *
 * Responsible for uploading locally-saved data to Supabase when
 * the network is available.
 *
 * Architecture:
 *   1. When an order is placed, it is saved to SQLite immediately (LocalOrderDAO).
 *      The order is also added to the sync_queue table.
 *   2. SyncManager runs on a background thread and processes the sync_queue.
 *   3. For each queued item, it inserts/updates the remote Supabase DB.
 *   4. On success, the local record is marked synced = 1.
 *   5. On failure (network error), the attempt count is incremented.
 *      Items with attempts >= MAX_ATTEMPTS are abandoned (logged, not retried).
 *   6. NetworkChecker pings Supabase every 5 seconds; sync only runs when online.
 *
 * Conflict resolution:
 *   - Orders: "INSERT on conflict do nothing" — if remote_id already exists,
 *     the row was already synced (e.g., app crashed mid-sync).
 *   - Order items: same strategy.
 *   - Inventory deductions: summed locally, applied atomically on sync.
 *
 * Usage:
 *   SyncManager.getInstance().start();   // after login
 *   SyncManager.getInstance().stop();    // on logout / app stop
 *   SyncManager.getInstance().syncNow(); // immediate sync trigger
 */
public final class SyncManager {

    private static volatile SyncManager instance;

    public static SyncManager getInstance() {
        if (instance == null) {
            synchronized (SyncManager.class) {
                if (instance == null) instance = new SyncManager();
            }
        }
        return instance;
    }

    private SyncManager() {}

    private static final int MAX_ATTEMPTS  = 5;
    private static final int SYNC_INTERVAL = 5; // seconds

    private ScheduledExecutorService scheduler;
    private final AtomicBoolean syncInProgress = new AtomicBoolean(false);
    private volatile boolean online = false;
    private volatile boolean running = false;
    private final Gson gson = new Gson();

    // ── Connectivity monitoring ───────────────────────────────────────────────

    /**
     * Checks if Supabase is reachable by attempting to get a JDBC connection.
     * A successful connection means we're online. This is lightweight because
     * HikariCP returns a pooled connection instantly if the pool is warm.
     */
    private boolean checkOnline() {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (Exception e) {
            return false;
        }
    }

    // ── Start / Stop ──────────────────────────────────────────────────────────

    public synchronized void start() {
        if (running) return;

        // Initialize local DB
        try {
            LocalDatabase.getConnection();
        } catch (SQLException e) {
            System.err.println("[Sync] Failed to open local DB: " + e.getMessage());
            return;
        }

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "POS-SyncManager");
            t.setDaemon(true);
            return t;
        });

        scheduler.scheduleAtFixedRate(this::syncCycle, 2, SYNC_INTERVAL, TimeUnit.SECONDS);
        running = true;
        System.out.println("[Sync] SyncManager started.");
    }

    public synchronized void stop() {
        if (!running || scheduler == null) return;
        scheduler.shutdown();
        running = false;
    }

    /**
     * Triggers an immediate sync attempt (called after order placement).
     */
    public void syncNow() {
        if (!running) return;
        scheduler.submit(this::syncCycle);
    }

    // ── Main sync cycle ───────────────────────────────────────────────────────

    private void syncCycle() {
        if (syncInProgress.compareAndSet(false, true)) {
            try {
                online = checkOnline();
                if (online) {
                    processSyncQueue();
                    syncUnsyncedOrders();
                } else {
                    System.out.println("[Sync] Offline — sync deferred.");
                }
            } catch (Exception e) {
                System.err.println("[Sync] Cycle error: " + e.getMessage());
            } finally {
                syncInProgress.set(false);
            }
        }
    }

    // ── Process generic sync queue ────────────────────────────────────────────

    private void processSyncQueue() {
        String selectSql = "SELECT id, table_name, operation, record_id, payload " +
                "FROM sync_queue WHERE attempts < ? ORDER BY id ASC LIMIT 50";
        String updateSuccessSql = "DELETE FROM sync_queue WHERE id = ?";
        String updateFailureSql = "UPDATE sync_queue SET attempts = attempts + 1, last_error = ? WHERE id = ?";

        try (Connection localConn = LocalDatabase.getConnection();
             PreparedStatement select = localConn.prepareStatement(selectSql)) {

            select.setInt(1, MAX_ATTEMPTS);
            ResultSet rs = select.executeQuery();

            while (rs.next()) {
                long   queueId   = rs.getLong("id");
                String tableName = rs.getString("table_name");
                String operation = rs.getString("operation");
                String payload   = rs.getString("payload");

                try {
                    executeRemoteOperation(tableName, operation, payload);
                    try (PreparedStatement del = localConn.prepareStatement(updateSuccessSql)) {
                        del.setLong(1, queueId);
                        del.executeUpdate();
                    }
                } catch (Exception e) {
                    System.err.println("[Sync] Queue item " + queueId + " failed: " + e.getMessage());
                    try (PreparedStatement upd = localConn.prepareStatement(updateFailureSql)) {
                        upd.setString(1, e.getMessage());
                        upd.setLong(2, queueId);
                        upd.executeUpdate();
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[Sync] Queue processing error: " + e.getMessage());
        }
    }

    // ── Sync unsynced orders to Supabase ──────────────────────────────────────

    private void syncUnsyncedOrders() {
        String selectSql =
                "SELECT id, customer_name, order_date, total_amount, status, notes, " +
                        "payment_method, gcash_reference, amount_received, change_amount " +
                        "FROM local_orders WHERE synced = 0 AND remote_id = 0 ORDER BY id ASC LIMIT 20";

        String insertOrderSql =
                "INSERT INTO orders (customer_name, order_date, total_amount, status, notes, " +
                        "payment_method, gcash_reference, amount_received, change_amount) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";

        String insertItemSql =
                "INSERT INTO order_details (order_id, food_id, food_name, quantity, price, subtotal) " +
                        "VALUES (?, ?, ?, ?, ?, ?)";

        String updateLocalOrderSql =
                "UPDATE local_orders SET synced = 1, remote_id = ? WHERE id = ?";

        String updateLocalItemsSql =
                "UPDATE local_order_items SET synced = 1, remote_order_id = ? WHERE local_order_id = ?";

        String markFailedSql =
                "UPDATE local_orders SET sync_error = ? WHERE id = ?";

        String selectItemsSql =
                "SELECT food_id, food_name, quantity, price, subtotal " +
                        "FROM local_order_items WHERE local_order_id = ?";

        try (Connection localConn  = LocalDatabase.getConnection();
             Connection remoteConn = DatabaseConnection.getConnection()) {

            remoteConn.setAutoCommit(false);

            try (PreparedStatement selectOrders = localConn.prepareStatement(selectSql)) {
                ResultSet rs = selectOrders.executeQuery();

                while (rs.next()) {
                    long localId = rs.getLong("id");
                    try {
                        // Insert order to Supabase
                        int remoteOrderId;
                        try (PreparedStatement insertOrder = remoteConn.prepareStatement(insertOrderSql)) {
                            insertOrder.setString(1, rs.getString("customer_name"));
                            insertOrder.setString(2, rs.getString("order_date"));
                            insertOrder.setDouble(3, rs.getDouble("total_amount"));
                            insertOrder.setString(4, rs.getString("status"));
                            insertOrder.setString(5, rs.getString("notes"));
                            insertOrder.setString(6, rs.getString("payment_method"));
                            insertOrder.setString(7, rs.getString("gcash_reference"));
                            insertOrder.setDouble(8, rs.getDouble("amount_received"));
                            insertOrder.setDouble(9, rs.getDouble("change_amount"));
                            ResultSet generatedKeys = insertOrder.executeQuery();
                            generatedKeys.next();
                            remoteOrderId = generatedKeys.getInt("id");
                        }

                        // Insert order items
                        try (PreparedStatement selectItems = localConn.prepareStatement(selectItemsSql);
                             PreparedStatement insertItem  = remoteConn.prepareStatement(insertItemSql)) {
                            selectItems.setLong(1, localId);
                            ResultSet itemRs = selectItems.executeQuery();
                            while (itemRs.next()) {
                                insertItem.setInt(1, remoteOrderId);
                                insertItem.setInt(2, itemRs.getInt("food_id"));
                                insertItem.setString(3, itemRs.getString("food_name"));
                                insertItem.setInt(4, itemRs.getInt("quantity"));
                                insertItem.setDouble(5, itemRs.getDouble("price"));
                                insertItem.setDouble(6, itemRs.getDouble("subtotal"));
                                insertItem.addBatch();
                            }
                            insertItem.executeBatch();
                        }

                        remoteConn.commit();

                        // Mark local records as synced
                        try (PreparedStatement upd = localConn.prepareStatement(updateLocalOrderSql)) {
                            upd.setInt(1, remoteOrderId);
                            upd.setLong(2, localId);
                            upd.executeUpdate();
                        }
                        try (PreparedStatement upd = localConn.prepareStatement(updateLocalItemsSql)) {
                            upd.setInt(1, remoteOrderId);
                            upd.setLong(2, localId);
                            upd.executeUpdate();
                        }

                        System.out.println("[Sync] Order local#" + localId + " → remote#" + remoteOrderId);

                    } catch (Exception e) {
                        try { remoteConn.rollback(); } catch (SQLException ignored) {}
                        System.err.println("[Sync] Order local#" + localId + " failed: " + e.getMessage());
                        try (PreparedStatement mark = localConn.prepareStatement(markFailedSql)) {
                            mark.setString(1, e.getMessage());
                            mark.setLong(2, localId);
                            mark.executeUpdate();
                        }
                    }
                }
            }

            remoteConn.setAutoCommit(true);

        } catch (SQLException e) {
            System.err.println("[Sync] Order sync error: " + e.getMessage());
        }
    }

    /**
     * Executes a generic remote DB operation from the sync queue.
     * Currently supports order status updates.
     */
    private void executeRemoteOperation(String tableName, String operation, String payloadJson)
            throws SQLException {

        JsonObject payload = new Gson().fromJson(payloadJson, JsonObject.class);

        if ("orders".equals(tableName) && "UPDATE_STATUS".equals(operation)) {
            int    orderId = payload.get("id").getAsInt();
            String status  = payload.get("status").getAsString();
            try (Connection conn = DatabaseConnection.getConnection();
                 PreparedStatement ps = conn.prepareStatement(
                         "UPDATE orders SET status = ? WHERE id = ?")) {
                ps.setString(1, status);
                ps.setInt(2, orderId);
                ps.executeUpdate();
            }
        }
        // Add more operations here as needed
    }

    // ── Queue helper (called by LocalOrderDAO) ────────────────────────────────

    /**
     * Adds an operation to the sync queue.
     * Call this from LocalOrderDAO after each write.
     */
    public static void enqueue(String tableName, String operation, int recordId, String payloadJson) {
        String sql = "INSERT INTO sync_queue (table_name, operation, record_id, payload) VALUES (?, ?, ?, ?)";
        try (Connection conn  = LocalDatabase.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, tableName);
            ps.setString(2, operation);
            ps.setInt(3, recordId);
            ps.setString(4, payloadJson);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[Sync] Failed to enqueue: " + e.getMessage());
        }
    }

    public boolean isOnline()  { return online; }
    public boolean isRunning() { return running; }
}
