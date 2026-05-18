package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PackagingDAO {

    // ── READ ALL ──────────────────────────────────────────────────────────────
    public List<Packaging> getAllPackaging() throws SQLException {
        List<Packaging> list = new ArrayList<>();
        String sql = "SELECT id, packaging_name, quantity, unit, price, low_stock_threshold " +
                     "FROM packaging ORDER BY packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    // ── READ LOW STOCK ────────────────────────────────────────────────────────
    public List<Packaging> getLowStockPackaging() throws SQLException {
        List<Packaging> list = new ArrayList<>();
        String sql = "SELECT id, packaging_name, quantity, unit, price, low_stock_threshold " +
                     "FROM packaging WHERE quantity <= low_stock_threshold ORDER BY packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs   = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    public void addPackaging(Packaging p) throws SQLException {
        String sql = "INSERT INTO packaging (packaging_name, quantity, unit, price, low_stock_threshold) " +
                     "VALUES (?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, p.getName());
            stmt.setDouble(2, p.getQuantity());
            stmt.setString(3, p.getUnit());
            stmt.setDouble(4, p.getPrice());
            stmt.setDouble(5, p.getLowStockThreshold());
            stmt.executeUpdate();
        }
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    public void updatePackaging(Packaging p) throws SQLException {
        String sql = "UPDATE packaging SET packaging_name=?, quantity=?, unit=?, price=?, " +
                     "low_stock_threshold=? WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, p.getName());
            stmt.setDouble(2, p.getQuantity());
            stmt.setString(3, p.getUnit());
            stmt.setDouble(4, p.getPrice());
            stmt.setDouble(5, p.getLowStockThreshold());
            stmt.setInt(6, p.getId());
            stmt.executeUpdate();
        }
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    public void deletePackaging(int id) throws SQLException {
        String sql = "DELETE FROM packaging WHERE id=?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
        }
    }

    // ── DEDUCT (called when an order is placed) ───────────────────────────────
    /**
     * Deducts packaging stock for a given menu item name × quantity sold.
     * Relies on the menu_packaging join table your teammate will create.
     * Safe to call now — if the table doesn't exist yet, it throws gracefully.
     */
    public void deductStockForMenuItem(String menuItemName, int quantitySold) throws SQLException {
        String lookupSql = "SELECT mp.packaging_id, mp.quantity_required " +
                           "FROM menu_packaging mp " +
                           "WHERE LOWER(mp.menu_item_name) = LOWER(?)";
        String deductSql = "UPDATE packaging SET quantity = quantity - ? WHERE id = ?";
        try (Connection conn   = DatabaseConnection.getConnection();
             PreparedStatement lookup = conn.prepareStatement(lookupSql);
             PreparedStatement deduct = conn.prepareStatement(deductSql)) {
            lookup.setString(1, menuItemName);
            ResultSet rs = lookup.executeQuery();
            while (rs.next()) {
                deduct.setDouble(1, rs.getDouble("quantity_required") * quantitySold);
                deduct.setInt(2, rs.getInt("packaging_id"));
                deduct.executeUpdate();
            }
        }
    }

    // ── Private mapper ────────────────────────────────────────────────────────
    private Packaging map(ResultSet rs) throws SQLException {
        return new Packaging(
                rs.getInt("id"),
                rs.getString("packaging_name"),
                rs.getDouble("quantity"),
                rs.getString("unit"),
                rs.getDouble("price"),
                rs.getDouble("low_stock_threshold")
        );
    }
}
