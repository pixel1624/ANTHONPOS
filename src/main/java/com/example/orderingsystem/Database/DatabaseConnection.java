package com.example.orderingsystem.Database;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

// SUPABASE — credentials loaded from db.properties (NOT committed to git)
public class DatabaseConnection {

    private static String URL;
    private static String USER;
    private static String PASSWORD;

    static {
        Properties props = new Properties();
        try (InputStream input = DatabaseConnection.class
                .getClassLoader()
                .getResourceAsStream("db.properties")) {

            if (input != null) {
                props.load(input);
                URL      = props.getProperty("DB_URL");
                USER     = props.getProperty("DB_USER");
                PASSWORD = props.getProperty("DB_PASSWORD");
            } else {
                // Fallback: read from system environment variables
                URL      = System.getenv("DB_URL");
                USER     = System.getenv("DB_USER");
                PASSWORD = System.getenv("DB_PASSWORD");
            }

        } catch (IOException e) {
            throw new ExceptionInInitializerError("Could not load db.properties: " + e.getMessage());
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}
