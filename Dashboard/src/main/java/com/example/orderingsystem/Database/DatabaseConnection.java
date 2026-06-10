package com.example.orderingsystem.Database;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;


//SUPABASE
public class DatabaseConnection {

    private static final String URL =
            "jdbc:postgresql://aws-1-ap-south-1.pooler.supabase.com:6543/postgres?sslmode=require";

    private static final String USER =
            "postgres.ovvmvgoeyszxzjqaoiqy";

    private static final String PASSWORD =
            "lwcsRJoyhkaHQfzr"; // your Supabase DB password, Move Database pass into a config file or enviroment variable

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }
}

/*
//SQLITE
public class DatabaseConnection {

    private static final String URL = "jdbc:sqlite:/Users/alexeus/Downloads/Dashboard/sqliteDB";

    public static Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(URL);

        // ENABLE FOREIGN KEY SUPPORT (REQUIRED FOR CASCADE)
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON");
        }

        return conn;
    }
}


 */