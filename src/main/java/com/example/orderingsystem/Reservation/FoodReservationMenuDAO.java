package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class FoodReservationMenuDAO {

    public static class MenuItem {
        public int foodId;
        public String name;
        public double price;

        public MenuItem(int foodId, String name, double price) {
            this.foodId = foodId;
            this.name = name;
            this.price = price;
        }
    }

    // Returns a map of Category Name -> List of MenuItems
    public Map<String, List<MenuItem>> getMenuByCategory() {
        Map<String, List<MenuItem>> result = new LinkedHashMap<>();

        String sql = "SELECT c.name AS category_name, f.id AS food_id, f.name AS food_name, f.selling_price " +
                "FROM foods f " +
                "JOIN categories c ON f.category_id = c.id " +
                "ORDER BY c.name ASC, f.name ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql);
             ResultSet rs = stmt.executeQuery()) {

            while (rs.next()) {
                String category = rs.getString("category_name");
                int foodId = rs.getInt("food_id");
                String foodName = rs.getString("food_name");
                double price = rs.getDouble("selling_price");

                result.computeIfAbsent(category, k -> new ArrayList<>())
                        .add(new MenuItem(foodId, foodName, price));
            }

        } catch (SQLException e) {
            e.printStackTrace();
        }

        return result;
    }
}