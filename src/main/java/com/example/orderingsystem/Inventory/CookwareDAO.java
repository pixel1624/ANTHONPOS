package com.example.orderingsystem.Inventory;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CookwareDAO {

    // ── READ ALL ──────────────────────────────────────────────────────────────
    public List<Cookware> getAllCookware() throws SQLException {
        List<Cookware> list = new ArrayList<>();
        String sql = "SELECT id, cookware_name, date_bought, batch_no, " +
                     "depreciation_months, purchase_cost, quantity, condition, notes " +
                     "FROM cookware ORDER BY cookware_name";
        try (Connection conn  = DatabaseConnection.getConnection();
             Statement stmt   = conn.createStatement();
             ResultSet rs     = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    // ── READ — items overdue or due within N days ─────────────────────────────
    public List<Cookware> getDepreciationAlerts(int withinDays) throws SQLException {
        List<Cookware> list = new ArrayList<>();
        // date_bought + depreciation_months ≤ today + withinDays
        String sql = "SELECT id, cookware_name, date_bought, batch_no, " +
                     "depreciation_months, purchase_cost, quantity, condition, notes " +
                     "FROM cookware " +
                     "WHERE depreciation_date <= CURRENT_DATE + INTERVAL '" + withinDays + " days' " +
                     "ORDER BY depreciation_date";
        try (Connection conn  = DatabaseConnection.getConnection();
             Statement stmt   = conn.createStatement();
             ResultSet rs     = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(map(rs));
            }
        }
        return list;
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    public void addCookware(Cookware c) throws SQLException {
        String sql = "INSERT INTO cookware " +
                     "(cookware_name, date_bought, batch_no, depreciation_months, " +
                     " purchase_cost, quantity, condition, notes) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setDate(2,   toSqlDate(c.getDateBought()));
            ps.setString(3, c.getBatchNo());
            ps.setInt(4,    c.getDepreciationMonths());
            ps.setDouble(5, c.getPurchaseCost());
            ps.setInt(6,    c.getQuantity());
            ps.setString(7, c.getCondition());
            ps.setString(8, c.getNotes());
            ps.executeUpdate();
        }
    }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    public void updateCookware(Cookware c) throws SQLException {
        String sql = "UPDATE cookware SET " +
                     "cookware_name=?, date_bought=?, batch_no=?, " +
                     "depreciation_months=?, purchase_cost=?, quantity=?, " +
                     "condition=?, notes=? " +
                     "WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getName());
            ps.setDate(2,   toSqlDate(c.getDateBought()));
            ps.setString(3, c.getBatchNo());
            ps.setInt(4,    c.getDepreciationMonths());
            ps.setDouble(5, c.getPurchaseCost());
            ps.setInt(6,    c.getQuantity());
            ps.setString(7, c.getCondition());
            ps.setString(8, c.getNotes());
            ps.setInt(9,    c.getId());
            ps.executeUpdate();
        }
    }

    // ── DELETE ────────────────────────────────────────────────────────────────
    public void deleteCookware(int id) throws SQLException {
        String sql = "DELETE FROM cookware WHERE id=?";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
    }

    // ── Private helpers ───────────────────────────────────────────────────────
    private Cookware map(ResultSet rs) throws SQLException {
        Date sqlDate = rs.getDate("date_bought");
        LocalDate dateBought = (sqlDate != null) ? sqlDate.toLocalDate() : null;
        return new Cookware(
                rs.getInt("id"),
                rs.getString("cookware_name"),
                dateBought,
                rs.getString("batch_no"),
                rs.getInt("depreciation_months"),
                rs.getDouble("purchase_cost"),
                rs.getInt("quantity"),
                rs.getString("condition"),
                rs.getString("notes")
        );
    }

    private Date toSqlDate(LocalDate d) {
        return (d != null) ? Date.valueOf(d) : null;
    }
}
