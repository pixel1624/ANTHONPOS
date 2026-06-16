package com.example.orderingsystem.Database;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * PHASE 3 — Backward-compatible shim.
 *
 * All existing DAO code calls DatabaseConnection.getConnection().
 * This class now delegates to DatabasePool (HikariCP) so every DAO
 * gets pooled connections without any changes to the DAO files themselves.
 *
 * The old DriverManager-based implementation is preserved as a comment
 * below in case you ever need to run without HikariCP on the classpath.
 */
public class DatabaseConnection {

    private DatabaseConnection() {}

    /**
     * Returns a pooled Connection from HikariCP.
     *
     * Callers must use try-with-resources:
     *   try (Connection conn = DatabaseConnection.getConnection()) { ... }
     *
     * Returning the connection to the pool happens automatically when the
     * try-with-resources block closes the connection object.
     */
    public static Connection getConnection() throws SQLException {
        return DatabasePool.getConnection();
    }

    // -----------------------------------------------------------------------
    // ORIGINAL IMPLEMENTATION (kept for reference — no longer used)
    // -----------------------------------------------------------------------
    //
    // private static String URL;
    // private static String USER;
    // private static String PASSWORD;
    //
    // static {
    //     Properties props = new Properties();
    //     try (InputStream input = DatabaseConnection.class
    //             .getClassLoader()
    //             .getResourceAsStream("db.properties")) {
    //
    //         if (input != null) {
    //             props.load(input);
    //             URL      = props.getProperty("DB_URL");
    //             USER     = props.getProperty("DB_USER");
    //             PASSWORD = props.getProperty("DB_PASSWORD");
    //         } else {
    //             URL      = System.getenv("DB_URL");
    //             USER     = System.getenv("DB_USER");
    //             PASSWORD = System.getenv("DB_PASSWORD");
    //         }
    //     } catch (IOException e) {
    //         throw new ExceptionInInitializerError("Could not load db.properties: " + e.getMessage());
    //     }
    // }
    //
    // public static Connection getConnection() throws SQLException {
    //     return DriverManager.getConnection(URL, USER, PASSWORD);
    // }
}