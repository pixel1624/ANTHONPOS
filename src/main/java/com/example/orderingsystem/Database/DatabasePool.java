package com.example.orderingsystem.Database;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;

/**
 * PHASE 3 — HikariCP Connection Pool
 *
 * Replaces DriverManager.getConnection() with a pooled data source.
 *
 * Benefits:
 *  - Eliminates ~50-300 ms TCP handshake per query (Supabase is remote!)
 *  - Connections are reused immediately from the pool
 *  - Idle connections are kept warm against Supabase's connection limits
 *  - Automatic connection health-check / eviction
 *
 * Usage (drop-in replacement for DatabaseConnection.getConnection()):
 *   try (Connection conn = DatabasePool.getConnection()) { ... }
 *
 * The old DatabaseConnection class is preserved for backward compatibility
 * but now delegates here.
 */
public class DatabasePool {

    private static volatile HikariDataSource dataSource;

    // Private constructor — static utility class
    private DatabasePool() {}

    /**
     * Lazily initialises the pool on first call (thread-safe double-checked locking).
     */
    private static HikariDataSource getDataSource() {
        if (dataSource == null) {
            synchronized (DatabasePool.class) {
                if (dataSource == null) {
                    dataSource = buildDataSource();
                }
            }
        }
        return dataSource;
    }

    /**
     * Builds and configures the HikariCP data source.
     *
     * Pool sizing rationale for Supabase (remote PostgreSQL via pgBouncer):
     *  - Supabase free tier supports ~60 simultaneous connections.
     *  - A JavaFX desktop app rarely needs more than 5 concurrent DB calls.
     *  - minimumIdle = 2  keeps two warm connections alive permanently.
     *  - maximumPoolSize = 8  prevents overloading Supabase.
     *  - connectionTimeout = 20 s  surface slow-network errors quickly.
     *  - idleTimeout = 300 s  release idle connections after 5 minutes.
     *  - maxLifetime = 1200 s  recycle connections before Supabase drops them.
     *  - keepaliveTime = 60 s  sends a lightweight ping every minute so
     *    Supabase's 5-minute idle timeout never kills our connections.
     *  - prepareThreshold=0 in the JDBC URL disables server-side prepared
     *    statements (required for pgBouncer transaction-mode pooling).
     */
    private static HikariDataSource buildDataSource() {
        // Load db.properties (same approach as the original DatabaseConnection)
        String url, user, password;
        Properties props = new Properties();
        try (InputStream input = DatabasePool.class
                .getClassLoader()
                .getResourceAsStream("db.properties")) {

            if (input != null) {
                props.load(input);
                url      = props.getProperty("DB_URL");
                user     = props.getProperty("DB_USER");
                password = props.getProperty("DB_PASSWORD");
            } else {
                // Fallback to environment variables
                url      = System.getenv("DB_URL");
                user     = System.getenv("DB_USER");
                password = System.getenv("DB_PASSWORD");
            }
        } catch (IOException e) {
            throw new ExceptionInInitializerError(
                    "DatabasePool: Could not load db.properties — " + e.getMessage());
        }

        if (url == null || user == null || password == null) {
            throw new ExceptionInInitializerError(
                    "DatabasePool: DB_URL, DB_USER, or DB_PASSWORD is null. " +
                            "Check db.properties or environment variables.");
        }

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(user);
        config.setPassword(password);
        config.addDataSourceProperty("prepareThreshold", "0");

        // Pool sizing
        config.setMinimumIdle(2);
        config.setMaximumPoolSize(8);

        // Timeouts (all in milliseconds unless noted)
        config.setConnectionTimeout(20_000);       // 20 s — fail fast on bad network
        config.setIdleTimeout(300_000);             // 5 min
        config.setMaxLifetime(1_200_000);           // 20 min — recycle before Supabase drops
        config.setKeepaliveTime(60_000);            // 60 s ping — prevents idle-timeout kills

        // PostgreSQL-specific settings
        config.setDriverClassName("org.postgresql.Driver");
        config.addDataSourceProperty("socketTimeout", "30");  // seconds
        config.addDataSourceProperty("connectTimeout", "20"); // seconds

        // Pool name (shows up in logs)
        config.setPoolName("POS-HikariPool");

        // Validate that a connection is alive before handing it out
        config.setConnectionTestQuery("SELECT 1");

        return new HikariDataSource(config);
    }

    /**
     * Returns a pooled Connection. Callers MUST use try-with-resources so the
     * connection is returned to the pool rather than closed.
     *
     * Example:
     *   try (Connection conn = DatabasePool.getConnection()) {
     *       // ... use conn
     *   }
     */
    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    /**
     * Shuts down the pool gracefully.
     * Call this from your Application.stop() override.
     */
    public static void shutdown() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}