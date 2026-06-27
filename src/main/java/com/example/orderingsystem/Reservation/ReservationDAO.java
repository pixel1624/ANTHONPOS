package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.List;

public class ReservationDAO {

    // ── Inner class for food item line entries ────────────────────────────
    public static class FoodItem {
        public final int    foodId;
        public final String name;
        public final double price;
        public final int    quantity;

        public FoodItem(int foodId, String name, double price, int quantity) {
            this.foodId   = foodId;
            this.name     = name;
            this.price    = price;
            this.quantity = quantity;
        }
    }

    // ── Create reservation_food_items table if not exists ─────────────────
    static {
        String sql = "CREATE TABLE IF NOT EXISTS reservation_food_items (" +
                "id BIGSERIAL PRIMARY KEY, " +
                "reservation_id INTEGER NOT NULL, " +
                "food_id INTEGER NOT NULL, " +
                "food_name VARCHAR(255) NOT NULL, " +
                "quantity INTEGER NOT NULL DEFAULT 1, " +
                "price DECIMAL(10,2) NOT NULL DEFAULT 0.00)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[ReservationDAO] reservation_food_items init: " + e.getMessage());
        }
    }

    /**
     * Inserts a reservation row and returns the generated ID, or -1 on failure.
     */
    public int addReservation(String name, String contact, String type,
                              String date, int orderPackage, int totalGuests,
                              String address, String paymentMethod, String notes,
                              String packageName, double price, String customOrder,
                              String paymentType, double amountPaid, double balance) {

        String sql = "INSERT INTO Reservation (NAME_OF_CLIENT, CONTACT_NUMBER, TYPE_OF_RESERVATION, " +
                "DATE, ORDER_PACKAGE, TOTAL_GUESTS, ADDRESS, PAYMENT_METHOD, NOTES, " +
                "PACKAGE_NAME, PRICE, CUSTOM_ORDER, PAYMENT_TYPE, AMOUNT_PAID, BALANCE) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            stmt.setString(1, name);
            stmt.setString(2, contact);
            stmt.setString(3, type);
            stmt.setString(4, date);
            stmt.setInt(5, orderPackage);
            stmt.setInt(6, totalGuests);
            stmt.setString(7, address);
            stmt.setString(8, paymentMethod);
            stmt.setString(9, notes);
            stmt.setString(10, packageName);
            stmt.setDouble(11, price);
            stmt.setString(12, customOrder);
            stmt.setString(13, paymentType);
            stmt.setDouble(14, amountPaid);
            stmt.setDouble(15, balance);

            stmt.executeUpdate();

            ResultSet keys = stmt.getGeneratedKeys();
            if (keys.next()) return keys.getInt(1);
            return -1;

        } catch (SQLException e) {
            e.printStackTrace();
            return -1;
        }
    }

    /**
     * Saves individual food items for a food reservation.
     * Call after addReservation() when type is "Food".
     */
    public boolean saveReservationFoodItems(int reservationId, List<FoodItem> items) {
        if (items == null || items.isEmpty()) return true;

        String sql = "INSERT INTO reservation_food_items " +
                "(reservation_id, food_id, food_name, quantity, price) VALUES (?,?,?,?,?)";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {

            for (FoodItem item : items) {
                stmt.setInt(1, reservationId);
                stmt.setInt(2, item.foodId);
                stmt.setString(3, item.name);
                stmt.setInt(4, item.quantity);
                stmt.setDouble(5, item.price);
                stmt.addBatch();
            }
            stmt.executeBatch();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}