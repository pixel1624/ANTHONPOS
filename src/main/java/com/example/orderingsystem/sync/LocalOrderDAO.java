package com.example.orderingsystem.sync;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import javafx.collections.ObservableList;

import java.sql.*;
import java.time.LocalDateTime;

import com.example.orderingsystem.Order.CartItem;

/**
 * PHASE 4 — Local Order DAO
 *
 * Saves orders to SQLite first (instant, no network needed).
 * The SyncManager then uploads them to Supabase in the background.
 *
 * Usage in OrderController (replace OrderDAO.saveOrder call):
 *
 *   int localId = LocalOrderDAO.saveOrderLocally(cartItems, total, ...);
 *   SyncManager.getInstance().syncNow(); // try immediate upload
 */
public final class LocalOrderDAO {

    private LocalOrderDAO() {}

    private static final Gson GSON = new Gson();

    /**
     * Saves an order to the local SQLite DB.
     * Returns the local SQLite row ID (not the Supabase ID).
     * Returns -1 on error.
     */
    public static long saveOrderLocally(
            ObservableList<CartItem> cartItems,
            double totalAmount,
            String customerName,
            String notes,
            String paymentMethod,
            String gcashReference,
            double amountReceived,
            double changeAmount) {

        String insertOrderSql =
                "INSERT INTO local_orders " +
                        "(customer_name, order_date, total_amount, status, notes, " +
                        "payment_method, gcash_reference, amount_received, change_amount, synced) " +
                        "VALUES (?, ?, ?, 'Pending', ?, ?, ?, ?, ?, 0)";

        String insertItemSql =
                "INSERT INTO local_order_items " +
                        "(local_order_id, food_id, food_name, quantity, price, subtotal, synced) " +
                        "VALUES (?, ?, ?, ?, ?, ?, 0)";

        try (Connection conn = LocalDatabase.getConnection()) {
            conn.setAutoCommit(false);

            long localOrderId;
            try (PreparedStatement ps = conn.prepareStatement(
                    insertOrderSql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setString(1, customerName);
                ps.setString(2, LocalDateTime.now().toString());
                ps.setDouble(3, totalAmount);
                ps.setString(4, notes);
                ps.setString(5, paymentMethod == null ? "Cash" : paymentMethod);
                ps.setString(6, gcashReference);
                ps.setDouble(7, amountReceived);
                ps.setDouble(8, changeAmount);
                ps.executeUpdate();

                ResultSet keys = ps.getGeneratedKeys();
                if (!keys.next()) { conn.rollback(); return -1; }
                localOrderId = keys.getLong(1);
            }

            try (PreparedStatement ps = conn.prepareStatement(insertItemSql)) {
                for (CartItem item : cartItems) {
                    ps.setLong(1, localOrderId);
                    ps.setInt(2, item.getId());
                    ps.setString(3, item.getName());
                    ps.setInt(4, item.getQuantity());
                    ps.setDouble(5, item.getPrice());
                    ps.setDouble(6, item.getSubtotal());
                    ps.addBatch();
                }
                ps.executeBatch();
            }

            conn.commit();
            conn.setAutoCommit(true);

            // Enqueue for remote sync
            JsonObject payload = new JsonObject();
            payload.addProperty("local_id", localOrderId);
            payload.addProperty("customer_name", customerName);
            payload.addProperty("total_amount", totalAmount);
            SyncManager.enqueue("orders", "INSERT", (int) localOrderId, GSON.toJson(payload));

            return localOrderId;

        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /**
     * Returns true if there are unsynced orders in the local DB.
     */
    public static boolean hasUnsyncedOrders() {
        String sql = "SELECT COUNT(*) FROM local_orders WHERE synced = 0";
        try (Connection conn  = LocalDatabase.getConnection();
             Statement  stmt  = conn.createStatement();
             ResultSet  rs    = stmt.executeQuery(sql)) {
            return rs.next() && rs.getInt(1) > 0;
        } catch (SQLException e) {
            return false;
        }
    }
}
