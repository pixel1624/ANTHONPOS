package com.example.orderingsystem.Database;

import java.sql.Connection;

public class SupabaseTest {
    public static void main(String[] args) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            System.out.println("✅ CONNECTED TO SUPABASE SUCCESSFULLY!");
        } catch (Exception e) {
            System.out.println("❌ FAILED:");
            e.printStackTrace();
        }
    }
}


