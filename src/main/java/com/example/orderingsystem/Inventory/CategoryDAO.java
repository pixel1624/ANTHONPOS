package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * DAO for ingredient_categories, packaging_categories, and cookware_categories tables.
 * Each tab in the Inventory screen has its own independent category list.
 */
public class CategoryDAO {

    public enum Type {
        INGREDIENT("ingredient_categories"),
        PACKAGING ("packaging_categories"),
        COOKWARE  ("cookware_categories");

        final String table;
        Type(String table) { this.table = table; }
    }

    // ── READ ──────────────────────────────────────────────────────────────────

    public List<String> getCategories(Type type) throws SQLException {
        List<String> list = new ArrayList<>();
        String sql = "SELECT name FROM " + type.table + " ORDER BY name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(rs.getString("name"));
        }
        return list;
    }

    /** Returns an ObservableList ready to bind to a ComboBox. */
    public ObservableList<String> getObservableCategories(Type type) throws SQLException {
        return FXCollections.observableArrayList(getCategories(type));
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    public void addCategory(Type type, String name) throws SQLException {
        String sql = "INSERT INTO " + type.table + " (name) VALUES (?) ON CONFLICT (name) DO NOTHING";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name.trim());
            ps.executeUpdate();
        }
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    public void renameCategory(Type type, String oldName, String newName) throws SQLException {
        String sql = "UPDATE " + type.table + " SET name = ? WHERE name = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newName.trim());
            ps.setString(2, oldName);
            ps.executeUpdate();
        }
    }

    // ── DELETE ────────────────────────────────────────────────────────────────

    /**
     * Deletes a category by name.
     * Because the FK is ON DELETE SET NULL, items that had this category
     * will simply have their category_id set to NULL (Uncategorized).
     */
    public void deleteCategory(Type type, String name) throws SQLException {
        String sql = "DELETE FROM " + type.table + " WHERE name = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.executeUpdate();
        }
    }

    // ── Lookup helpers ────────────────────────────────────────────────────────

    public Integer getCategoryId(Type type, String name) throws SQLException {
        if (name == null || name.isBlank()) return null;
        String sql = "SELECT id FROM " + type.table + " WHERE name = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getInt("id") : null;
        }
    }

    public String getCategoryName(Type type, int id) throws SQLException {
        String sql = "SELECT name FROM " + type.table + " WHERE id = ?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            return rs.next() ? rs.getString("name") : null;
        }
    }
}
