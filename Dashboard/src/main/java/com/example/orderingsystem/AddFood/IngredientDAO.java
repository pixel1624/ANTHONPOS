package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class IngredientDAO {

    // ── ADD ──────────────────────────────────────────────────────────────────────
    public static void addIngredient(int foodId, String name, String quantity, double price) {
        String sql = "INSERT INTO food_ingredients(food_id, name, quantity, price) VALUES(?,?,?,?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, foodId);
            stmt.setString(2, name);
            stmt.setString(3, quantity);
            stmt.setDouble(4, price);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── DELETE ───────────────────────────────────────────────────────────────────
    public static void deleteIngredient(int id) {
        String sql = "DELETE FROM food_ingredients WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── UPDATE ───────────────────────────────────────────────────────────────────
    public static void updateIngredient(int id, String name, String quantity, double price) {
        String sql = "UPDATE food_ingredients SET name=?, quantity=?, price=? WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, name);
            stmt.setString(2, quantity);
            stmt.setDouble(3, price);
            stmt.setInt(4, id);
            stmt.executeUpdate();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    // ── GET ALL BY FOOD ───────────────────────────────────────────────────────────
    public static List<Ingredient> getIngredientsByFood(int foodId) {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT * FROM food_ingredients WHERE food_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, foodId);
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"),
                        rs.getInt("food_id"),
                        rs.getString("name"),
                        rs.getString("quantity"),
                        rs.getDouble("price")
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return list;
    }

    // ── GET TOTAL INGREDIENT COST FOR A FOOD ─────────────────────────────────────
    public static double getTotalCost(int foodId) {
        String sql = "SELECT COALESCE(SUM(price), 0) FROM food_ingredients WHERE food_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, foodId);
            ResultSet rs = stmt.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return 0;
    }
}
