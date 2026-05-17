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

    /**
     * Returns a list of inventory ingredient names that are at or below their
     * low_stock_threshold AND are linked to any of the given menu item names.
     */
    public List<String> getLowStockIngredientsForMenuItems(List<String> menuItemNames) throws SQLException {
        if (menuItemNames == null || menuItemNames.isEmpty()) return new ArrayList<>();

        // Build  IN (?, ?, ...)  placeholders
        String placeholders = menuItemNames.stream()
                .map(n -> "LOWER(?)")
                .collect(java.util.stream.Collectors.joining(", "));

        String sql = "SELECT DISTINCT i.ingredient_name " +
                     "FROM inventory i " +
                     "JOIN menu_ingredients mi ON mi.inventory_id = i.id " +
                     "WHERE LOWER(mi.menu_item_name) IN (" + placeholders + ") " +
                     "  AND i.quantity <= i.low_stock_threshold " +
                     "ORDER BY i.ingredient_name";

        List<String> lowStockNames = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < menuItemNames.size(); i++) {
                stmt.setString(i + 1, menuItemNames.get(i).toLowerCase());
            }
            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                lowStockNames.add(rs.getString("ingredient_name"));
            }
        }
        return lowStockNames;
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