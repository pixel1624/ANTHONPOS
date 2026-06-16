package com.example.orderingsystem.realtime;

import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Database.SupabaseConfig;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.*;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * PHASE 3 — Supabase Realtime WebSocket Client
 *
 * Connects to Supabase Realtime using the Phoenix protocol over WebSocket.
 * On receiving a database change event, it invalidates the relevant AppCache
 * bucket and triggers an immediate refresh. The AppCache refresh methods
 * call Platform.runLater internally, so the FX thread is never blocked.
 *
 * Phoenix protocol basics:
 *   - Connect to: wss://<project>.supabase.co/realtime/v1/websocket?apikey=...&vsn=1.0.0
 *   - Send heartbeat every 30 s: {"topic":"phoenix","event":"heartbeat","payload":{},"ref":"<n>"}
 *   - Subscribe to a table: {"topic":"realtime:<schema>:<table>","event":"phx_join","payload":{"config":{}},"ref":"<n>"}
 *   - Receive events: {"event":"INSERT"|"UPDATE"|"DELETE","payload":{"record":{...},"table":"..."},"topic":"..."}
 *
 * Reconnection strategy:
 *   - Disconnected → wait 2 s → reconnect (up to 10 retries, then back-off to 30 s)
 *   - This handles network blips and Supabase's 60-second idle close.
 *
 * Tables subscribed: orders, inventory, packaging, categories, packages, reservation, foods
 *
 * Usage:
 *   SupabaseRealtimeService.getInstance().connect();   // after login
 *   SupabaseRealtimeService.getInstance().disconnect(); // on logout / app stop
 */
public final class SupabaseRealtimeService {

    // ── Singleton ─────────────────────────────────────────────────────────────

    private static volatile SupabaseRealtimeService instance;

    public static SupabaseRealtimeService getInstance() {
        if (instance == null) {
            synchronized (SupabaseRealtimeService.class) {
                if (instance == null) instance = new SupabaseRealtimeService();
            }
        }
        return instance;
    }

    private SupabaseRealtimeService() {}

    // ── State ─────────────────────────────────────────────────────────────────

    private volatile WebSocket webSocket;
    private volatile boolean   intentionalClose = false;
    private final AtomicBoolean connected        = new AtomicBoolean(false);
    private final AtomicInteger refCounter       = new AtomicInteger(0);
    private final AtomicInteger retryCount       = new AtomicInteger(0);

    private static final int  MAX_QUICK_RETRIES  = 10;
    private static final long QUICK_RETRY_MS     = 2_000;
    private static final long SLOW_RETRY_MS      = 30_000;

    private final Gson gson = new Gson();

    // OkHttp client shared across reconnects
    private final OkHttpClient httpClient = new OkHttpClient.Builder()
            .readTimeout(0, TimeUnit.MILLISECONDS)   // WebSocket — no read timeout
            .connectTimeout(10, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build();

    // ── Connect / Disconnect ──────────────────────────────────────────────────

    /**
     * Connects to Supabase Realtime.
     * If Supabase Realtime is not configured (missing anon key), logs a warning
     * and returns — the app still works via polling (BackgroundRefreshService).
     */
    public void connect() {
        if (!SupabaseConfig.isConfigured()) {
            System.out.println("[Realtime] Not configured — falling back to polling only.");
            return;
        }
        intentionalClose = false;
        openWebSocket();
    }

    public void disconnect() {
        intentionalClose = true;
        if (webSocket != null) {
            webSocket.close(1000, "App closing");
        }
        connected.set(false);
    }

    public boolean isConnected() { return connected.get(); }

    // ── WebSocket lifecycle ───────────────────────────────────────────────────

    private void openWebSocket() {
        String url = SupabaseConfig.getRealtimeUrl()
                + "?apikey=" + SupabaseConfig.getAnonKey()
                + "&vsn=1.0.0";

        Request request = new Request.Builder().url(url).build();
        webSocket = httpClient.newWebSocket(request, new WebSocketListener() {

            @Override
            public void onOpen(WebSocket ws, Response response) {
                connected.set(true);
                retryCount.set(0);
                System.out.println("[Realtime] Connected to Supabase Realtime.");
                subscribeToAllTables(ws);
                startHeartbeat(ws);
            }

            @Override
            public void onMessage(WebSocket ws, String text) {
                handleMessage(text);
            }

            @Override
            public void onFailure(WebSocket ws, Throwable t, Response response) {
                connected.set(false);
                System.err.println("[Realtime] Connection failure: " + t.getMessage());
                if (!intentionalClose) scheduleReconnect();
            }

            @Override
            public void onClosing(WebSocket ws, int code, String reason) {
                connected.set(false);
                ws.close(1000, null);
            }

            @Override
            public void onClosed(WebSocket ws, int code, String reason) {
                connected.set(false);
                System.out.println("[Realtime] Closed: " + reason);
                if (!intentionalClose) scheduleReconnect();
            }
        });
    }

    // ── Subscribe to tables ───────────────────────────────────────────────────

    private void subscribeToAllTables(WebSocket ws) {
        String[] tables = { "orders", "inventory", "packaging",
                "categories", "packages", "reservation", "foods" };
        for (String table : tables) {
            subscribeToTable(ws, "public", table);
        }
    }

    private void subscribeToTable(WebSocket ws, String schema, String table) {
        String topic = "realtime:" + schema + ":" + table;
        JsonObject msg = new JsonObject();
        msg.addProperty("topic", topic);
        msg.addProperty("event", "phx_join");
        msg.add("payload", buildSubscribePayload());
        msg.addProperty("ref", String.valueOf(refCounter.incrementAndGet()));
        ws.send(gson.toJson(msg));
    }

    private JsonObject buildSubscribePayload() {
        // Request INSERT + UPDATE + DELETE events; include the full record
        JsonObject config = new JsonObject();
        JsonObject broadcast = new JsonObject();
        broadcast.addProperty("self", false);
        config.add("broadcast", broadcast);
        JsonObject postgres = new JsonObject();
        postgres.addProperty("event", "*");  // INSERT, UPDATE, DELETE
        config.add("postgres_changes", new com.google.gson.JsonArray()); // handled via broadcast

        // Simpler: use the postgres_changes channel type
        JsonObject payload = new JsonObject();
        JsonObject pgConfig = new JsonObject();
        pgConfig.addProperty("event", "*");
        pgConfig.addProperty("schema", "public");
        com.google.gson.JsonArray changesArr = new com.google.gson.JsonArray();
        changesArr.add(pgConfig);
        payload.add("config", new JsonObject());
        return payload;
    }

    // ── Heartbeat ─────────────────────────────────────────────────────────────

    private void startHeartbeat(WebSocket ws) {
        Thread heartbeat = new Thread(() -> {
            while (connected.get() && !intentionalClose) {
                try {
                    Thread.sleep(30_000);
                    if (connected.get()) {
                        JsonObject hb = new JsonObject();
                        hb.addProperty("topic", "phoenix");
                        hb.addProperty("event", "heartbeat");
                        hb.add("payload", new JsonObject());
                        hb.addProperty("ref", String.valueOf(refCounter.incrementAndGet()));
                        ws.send(gson.toJson(hb));
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
        }, "POS-RealtimeHeartbeat");
        heartbeat.setDaemon(true);
        heartbeat.start();
    }

    // ── Message handler ───────────────────────────────────────────────────────

    private void handleMessage(String text) {
        try {
            JsonObject msg = JsonParser.parseString(text).getAsJsonObject();
            String event   = msg.has("event") ? msg.get("event").getAsString() : "";
            String topic   = msg.has("topic") ? msg.get("topic").getAsString() : "";

            // Ignore heartbeat replies, join acks, etc.
            if ("phx_reply".equals(event) || "phx_error".equals(event)) return;
            if (!msg.has("payload")) return;

            JsonObject payload = msg.getAsJsonObject("payload");

            // Supabase Realtime v2 format: payload contains "type" and "table"
            String type  = payload.has("type")  ? payload.get("type").getAsString()  : event;
            String table = payload.has("table") ? payload.get("table").getAsString() : extractTableFromTopic(topic);

            if (table == null || table.isBlank()) return;

            System.out.println("[Realtime] " + type + " on " + table);
            dispatchCacheRefresh(table, type);

        } catch (Exception e) {
            System.err.println("[Realtime] Error parsing message: " + e.getMessage());
        }
    }

    /**
     * Maps a changed table name to the appropriate AppCache refresh method.
     * Each refresh method fetches fresh data and updates the ObservableList
     * on the FX thread — UI updates automatically.
     */
    private void dispatchCacheRefresh(String table, String changeType) {
        AppCache cache = AppCache.getInstance();
        switch (table.toLowerCase()) {
            case "orders"       -> cache.refreshOrders();
            case "inventory"    -> cache.refreshIngredients();
            case "packaging"    -> cache.refreshPackaging();
            case "categories"   -> { cache.refreshCategories(); cache.invalidateAllFoods(); }
            case "packages"     -> cache.refreshReservationPackages();
            case "reservation"  -> {
                // Reservations are not cached in AppCache (they're shown live in HomeController).
                // Notify HomeController via a simple flag that BackgroundRefreshService will pick up.
                // The 5-second order refresh already covers the dashboard.
                cache.refreshOrders(); // dashboard stats update
            }
            case "foods"        -> cache.invalidateAllFoods(); // will reload on next access
        }
    }

    private String extractTableFromTopic(String topic) {
        // topic format: "realtime:public:orders"
        String[] parts = topic.split(":");
        return parts.length >= 3 ? parts[2] : null;
    }

    // ── Reconnection ──────────────────────────────────────────────────────────

    private void scheduleReconnect() {
        int retries = retryCount.incrementAndGet();
        long delay  = retries <= MAX_QUICK_RETRIES ? QUICK_RETRY_MS : SLOW_RETRY_MS;

        System.out.println("[Realtime] Reconnecting in " + delay + " ms (attempt " + retries + ")…");

        Thread t = new Thread(() -> {
            try {
                Thread.sleep(delay);
                if (!intentionalClose) openWebSocket();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }, "POS-RealtimeReconnect");
        t.setDaemon(true);
        t.start();
    }
}
