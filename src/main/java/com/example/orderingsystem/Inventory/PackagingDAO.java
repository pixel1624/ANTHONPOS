package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PackagingDAO {

    // ── READ ALL ──────────────────────────────────────────────────────────────

    public List<Packaging> getAllPackaging() throws SQLException {
        List<Packaging> list = new ArrayList<>();
        String sql = "SELECT p.id, p.packaging_name, p.quantity, p.unit, p.price, " +
                     "       COALESCE(p.price_quantity, 1) AS price_quantity, " +
                     "       p.low_stock_threshold, COALESCE(c.name, '') AS category " +
                     "FROM packaging p " +
                     "LEFT JOIN packaging_categories c ON c.id = p.category_id " +
                     "ORDER BY p.packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    // ── READ LOW STOCK ────────────────────────────────────────────────────────

    public List<Packaging> getLowStockPackaging() throws SQLException {
        List<Packaging> list = new ArrayList<>();
        String sql = "SELECT p.id, p.packaging_name, p.quantity, p.unit, p.price, " +
                     "       COALESCE(p.price_quantity, 1) AS price_quantity, " +
                     "       p.low_stock_threshold, COALESCE(c.name, '') AS category " +
                     "FROM packaging p " +
                     "LEFT JOIN packaging_categories c ON c.id = p.category_id " +
                     "WHERE p.quantity <= p.low_stock_threshold " +
                     "ORDER BY p.packaging_name";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt  = conn.createStatement();
             ResultSet rs    = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    // ── Duplicate check ───────────────────────────────────────────────────────

    private boolean nameExists(String name, int excludeId) throws SQLException {
        String sql = "SELECT 1 FROM packaging WHERE LOWER(packaging_name) = LOWER(?) AND id <> ? LIMIT 1";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setInt(2, excludeId);
            return ps.executeQuery().next();
        }
    }

    // ── CREATE ────────────────────────────────────────────────────────────────

    public void addPackaging(Packaging p, Integer categoryId) throws SQLException, DuplicateNameException {
        if (nameExists(p.getName(), -1))
            throw new DuplicateNameException("A packaging item named \"" + p.getName() + "\" already exists.");
        String sql = "INSERT INTO packaging " +
                     "(packaging_name, quantity, unit, price, price_quantity, low_stock_threshold, category_id) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getName());
            ps.setDouble(2, p.getQuantity());
            ps.setString(3, p.getUnit());
            ps.setDouble(4, p.getPrice());
            ps.setDouble(5, p.getPriceQuantity());
            ps.setDouble(6, p.getLowStockThreshold());
            if (categoryId != null) ps.setInt(7, categoryId);
            else                    ps.setNull(7, Types.INTEGER);
            ps.executeUpdate();
        }
    }

    public void addPackaging(Packaging p) throws SQLException, DuplicateNameException { addPackaging(p, null); }

    // ── UPDATE ────────────────────────────────────────────────────────────────

    public void updatePackaging(Packaging p, Integer categoryId) throws SQLException, DuplicateNameException {
        if (nameExists(p.getName(), p.getId()))
            throw new DuplicateNameException("A packaging item named \"" + p.getName() + "\" already exists.");
        String sql = "UPDATE packaging SET packaging_name=?, quantity=?, unit=?, " +
                     "price=?, price_quantity=?, low_stock_threshold=?, category_id=? WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, p.getName());
            ps.setDouble(2, p.getQuantity());
            ps.setString(3, p.getUnit());
            ps.setDouble(4, p.getPrice());
            ps.setDouble(5, p.getPriceQuantity());
            ps.setDouble(6, p.getLowStockThreshold());
            if (categoryId != null) ps.setInt(7, categoryId);
            else                    ps.setNull(7, Types.INTEGER);
            ps.setInt(8, p.getId());
            ps.executeUpdate();
        }
    }

    public void updatePackaging(Packaging p) throws SQLException, DuplicateNameException { updatePackaging(p, null); }

    // ── DELETE ────────────────────────────────────────────────────────────────

    public void deletePackaging(int id) throws SQLException {
        String sql = "DELETE FROM packaging WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // ── DEDUCT ────────────────────────────────────────────────────────────────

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
                rs.getDouble("price_quantity"),
                rs.getDouble("low_stock_threshold"),
                rs.getString("category")
        );
    }
}
