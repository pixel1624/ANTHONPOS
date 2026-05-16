package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InventoryDAO {

    public List<Ingredient> getAllIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT id, ingredient_name, quantity, unit, price, low_stock_threshold FROM inventory ORDER BY ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"), rs.getString("ingredient_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("low_stock_threshold")
                ));
            }
        }
        return list;
    }

    public void addIngredient(Ingredient i) throws SQLException {
        String sql = "INSERT INTO inventory (ingredient_name, quantity, unit, price, low_stock_threshold) VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, i.getName());
            stmt.setDouble(2, i.getQuantity());
            stmt.setString(3, i.getUnit());
            stmt.setDouble(4, i.getPrice());
            stmt.setDouble(5, i.getLowStockThreshold());
            stmt.executeUpdate();
        }
    }

    public void updateIngredient(Ingredient i) throws SQLException {
        String sql = "UPDATE inventory SET ingredient_name=?, quantity=?, unit=?, price=?, low_stock_threshold=? WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, i.getName());
            stmt.setDouble(2, i.getQuantity());
            stmt.setString(3, i.getUnit());
            stmt.setDouble(4, i.getPrice());
            stmt.setDouble(5, i.getLowStockThreshold());
            stmt.setInt(6, i.getId());
            stmt.executeUpdate();
        }
    }

    public void deleteIngredient(int id) throws SQLException {
        String sql = "DELETE FROM inventory WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        }
    }

    public List<Ingredient> getLowStockIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT id, ingredient_name, quantity, unit, price, low_stock_threshold FROM inventory WHERE quantity <= low_stock_threshold ORDER BY ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"), rs.getString("ingredient_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("low_stock_threshold")
                ));
            }
        }
        return list;
    }

    public void deductStockForMenuItem(String menuItemName, int quantitySold) throws SQLException {
        String lookupSql = "SELECT mi.inventory_id, mi.quantity_required FROM menu_ingredients mi WHERE LOWER(mi.menu_item_name) = LOWER(?)";
        String deductSql = "UPDATE inventory SET quantity = quantity - ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement lookup = conn.prepareStatement(lookupSql);
             PreparedStatement deduct = conn.prepareStatement(deductSql)) {
            lookup.setString(1, menuItemName);
            ResultSet rs = lookup.executeQuery();
            while (rs.next()) {
                deduct.setDouble(1, rs.getDouble("quantity_required") * quantitySold);
                deduct.setInt(2, rs.getInt("inventory_id"));
                deduct.executeUpdate();
            }
        }
    }
}