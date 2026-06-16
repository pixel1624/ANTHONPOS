package com.example.orderingsystem.sync;

import java.io.File;
import java.sql.*;

/**
 * PHASE 4 — Local SQLite Database
 *
 * Manages the local SQLite database file used for offline caching.
 * The database file is stored in the user's home directory under .pos_system/
 * so it persists across app restarts.
 *
 * Usage:
 *   Connection conn = LocalDatabase.getConnection();
 *
 * The schema is created automatically on first call to getConnection().
 */
public final class LocalDatabase {

    private static final String DB_DIR  = System.getProperty("user.home") + File.separator + ".pos_system";
    private static final String DB_PATH = DB_DIR + File.separator + "pos_local.db";

    private static volatile Connection connection;

    private LocalDatabase() {}

    public static synchronized Connection getConnection() throws SQLException {
        if (connection == null || connection.isClosed()) {
            // Ensure directory exists
            new File(DB_DIR).mkdirs();

            connection = DriverManager.getConnection("jdbc:sqlite:" + DB_PATH);
            connection.setAutoCommit(true);

            // Enable WAL mode for better concurrent read/write performance
            try (Statement stmt = connection.createStatement()) {
                stmt.execute("PRAGMA journal_mode=WAL");
                stmt.execute("PRAGMA synchronous=NORMAL");
                stmt.execute("PRAGMA foreign_keys=ON");
            }

            initSchema(connection);
        }
        return connection;
    }

    private static void initSchema(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS local_orders (" +
                            "    id              INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "    remote_id       INTEGER DEFAULT 0," +
                            "    customer_name   TEXT," +
                            "    order_date      TEXT NOT NULL," +
                            "    total_amount    REAL NOT NULL," +
                            "    status          TEXT NOT NULL DEFAULT 'Pending'," +
                            "    notes           TEXT," +
                            "    payment_method  TEXT," +
                            "    gcash_reference TEXT," +
                            "    amount_received REAL DEFAULT 0," +
                            "    change_amount   REAL DEFAULT 0," +
                            "    synced          INTEGER NOT NULL DEFAULT 0," +
                            "    sync_error      TEXT" +
                            ")"
            );
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS local_order_items (" +
                            "    id              INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "    local_order_id  INTEGER NOT NULL REFERENCES local_orders(id) ON DELETE CASCADE," +
                            "    remote_order_id INTEGER DEFAULT 0," +
                            "    food_id         INTEGER NOT NULL," +
                            "    food_name       TEXT NOT NULL," +
                            "    quantity        INTEGER NOT NULL," +
                            "    price           REAL NOT NULL," +
                            "    subtotal        REAL NOT NULL," +
                            "    synced          INTEGER NOT NULL DEFAULT 0" +
                            ")"
            );
            stmt.execute(
                    "CREATE TABLE IF NOT EXISTS sync_queue (" +
                            "    id          INTEGER PRIMARY KEY AUTOINCREMENT," +
                            "    table_name  TEXT NOT NULL," +
                            "    operation   TEXT NOT NULL," +
                            "    record_id   INTEGER," +
                            "    payload     TEXT NOT NULL," +
                            "    created_at  TEXT NOT NULL DEFAULT (datetime('now'))," +
                            "    attempts    INTEGER NOT NULL DEFAULT 0," +
                            "    last_error  TEXT" +
                            ")"
            );
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_local_orders_synced ON local_orders(synced)");
            stmt.execute("CREATE INDEX IF NOT EXISTS idx_sync_queue_attempts ON sync_queue(attempts)");
        }
    }

    public static void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
