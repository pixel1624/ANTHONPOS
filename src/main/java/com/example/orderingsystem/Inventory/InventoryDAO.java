package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class InventoryDAO {

    // ── READ ALL ──────────────────────────────────────────────────────────────

    public List<Ingredient> getAllIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                     "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                     "FROM inventory i " +
                     "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                     "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"),
                        rs.getString("ingredient_name"),
                        rs.getDouble("quantity"),
                        rs.getString("unit"),
                        rs.getDouble("price"),
                        rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        }
        return list;
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    public void addIngredient(Ingredient i, Integer categoryId) throws SQLException {
        String sql = "INSERT INTO inventory " +
                     "(ingredient_name, quantity, unit, price, low_stock_threshold, category_id) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, i.getName());
            ps.setDouble(2, i.getQuantity());
            ps.setString(3, i.getUnit());
            ps.setDouble(4, i.getPrice());
            ps.setDouble(5, i.getLowStockThreshold());
            if (categoryId != null) ps.setInt(6, categoryId);
            else                    ps.setNull(6, Types.INTEGER);
            ps.executeUpdate();
        }
    }

    /** Legacy overload — no category. */
    public void addIngredient(Ingredient i) throws SQLException {
        addIngredient(i, null);
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    public void updateIngredient(Ingredient i, Integer categoryId) throws SQLException {
        String sql = "UPDATE inventory SET ingredient_name=?, quantity=?, unit=?, " +
                     "price=?, low_stock_threshold=?, category_id=? WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, i.getName());
            ps.setDouble(2, i.getQuantity());
            ps.setString(3, i.getUnit());
            ps.setDouble(4, i.getPrice());
            ps.setDouble(5, i.getLowStockThreshold());
            if (categoryId != null) ps.setInt(6, categoryId);
            else                    ps.setNull(6, Types.INTEGER);
            ps.setInt(7, i.getId());
            ps.executeUpdate();
        }
    }

    /** Legacy overload — keeps category unchanged (sets to NULL). */
    public void updateIngredient(Ingredient i) throws SQLException {
        updateIngredient(i, null);
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    public void deleteIngredient(int id) throws SQLException {
        String sql = "DELETE FROM inventory WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // ── LOW STOCK ─────────────────────────────────────────────────────────────

    public List<Ingredient> getLowStockIngredients() throws SQLException {
        List<Ingredient> list = new ArrayList<>();
        String sql = "SELECT i.id, i.ingredient_name, i.quantity, i.unit, i.price, " +
                     "       i.low_stock_threshold, COALESCE(c.name, '') AS category " +
                     "FROM inventory i " +
                     "LEFT JOIN ingredient_categories c ON c.id = i.category_id " +
                     "WHERE i.quantity <= i.low_stock_threshold " +
                     "ORDER BY i.ingredient_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new Ingredient(
                        rs.getInt("id"), rs.getString("ingredient_name"),
                        rs.getDouble("quantity"), rs.getString("unit"),
                        rs.getDouble("price"), rs.getDouble("low_stock_threshold"),
                        rs.getString("category")
                ));
            }
        }
        return list;
    }

    public List<String> getLowStockIngredientsForMenuItems(List<String> menuItemNames) throws SQLException {
        if (menuItemNames == null || menuItemNames.isEmpty()) return new ArrayList<>();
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
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            for (int i = 0; i < menuItemNames.size(); i++)
                ps.setString(i + 1, menuItemNames.get(i).toLowerCase());
            ResultSet rs = ps.executeQuery();
            while (rs.next()) lowStockNames.add(rs.getString("ingredient_name"));
        }
        return lowStockNames;
    }

    // ── DEDUCT ────────────────────────────────────────────────────────────────

    public void deductStockForMenuItem(String menuItemName, int quantitySold) throws SQLException {
        String lookupSql = "SELECT mi.inventory_id, mi.quantity_required FROM menu_ingredients mi WHERE LOWER(mi.menu_item_name) = LOWER(?)";
        String deductSql = "UPDATE inventory SET quantity = quantity - ? WHERE id = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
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
