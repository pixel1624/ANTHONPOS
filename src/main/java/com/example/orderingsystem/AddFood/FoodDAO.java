package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class FoodDAO {

    // ── ADD FOOD ──────────────────────────────────────────────────────────────
    public static void addFood(String name, double sellingPrice, int categoryId) {
        String sql =
                "INSERT INTO foods(name, price, selling_price, category_id) VALUES(?,0,?,?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setDouble(2, sellingPrice);
            stmt.setInt(3, categoryId);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── RENAME FOOD ───────────────────────────────────────────────────────────
    public static void renameFood(int id, String newName) {
        String sql = "UPDATE foods SET name = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, newName);
            stmt.setInt(2, id);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── MOVE FOOD TO ANOTHER CATEGORY ────────────────────────────────────────
    public static boolean updateFoodCategory(int foodId, int newCategoryId) {
        String sql = "UPDATE foods SET category_id = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, newCategoryId);
            stmt.setInt(2, foodId);
            return stmt.executeUpdate() > 0;
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
    }

    // ── DELETE FOOD ───────────────────────────────────────────────────────────
    public static void deleteFood(int id) {
        String sql = "DELETE FROM foods WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── UPDATE SELLING PRICE ──────────────────────────────────────────────────
    public static void updateSellingPrice(int id, double sellingPrice) {
        String sql = "UPDATE foods SET selling_price = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDouble(1, sellingPrice);
            stmt.setInt(2, id);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── UPDATE INGREDIENT COST (auto-sync from recipe) ────────────────────────
    public static void updateIngredientCost(int foodId, double totalCost) {
        String sql = "UPDATE foods SET price = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setDouble(1, totalCost);
            stmt.setInt(2, foodId);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── GET ALL BY CATEGORY ───────────────────────────────────────────────────
    public static List<MenuItem> getFoodsByCategory(int categoryId) {
        List<MenuItem> list = new ArrayList<>();
        String sql =
                "SELECT id, name, price, selling_price, category_id " +
                        "FROM foods WHERE category_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, categoryId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(new MenuItem(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getDouble("price"),
                        rs.getDouble("selling_price"),
                        rs.getInt("category_id")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ── GET FOOD BY ID ────────────────────────────────────────────────────────
    public static MenuItem getFoodById(int foodId) {
        String sql =
                "SELECT id, name, price, selling_price, category_id " +
                        "FROM foods WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, foodId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) {
                return new MenuItem(
                        rs.getInt("id"),
                        rs.getString("name"),
                        rs.getDouble("price"),
                        rs.getDouble("selling_price"),
                        rs.getInt("category_id")
                );
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }
}