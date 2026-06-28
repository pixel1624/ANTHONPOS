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
        String sql = "SELECT cw.id, cw.cookware_name, cw.date_bought, cw.batch_no, " +
                     "       cw.depreciation_months, cw.purchase_cost, cw.quantity, " +
                     "       cw.condition, cw.notes, COALESCE(c.name, '') AS category " +
                     "FROM cookware cw " +
                     "LEFT JOIN cookware_categories c ON c.id = cw.category_id " +
                     "ORDER BY cw.cookware_name";
        try (Connection conn  = DatabaseConnection.getConnection();
             Statement stmt   = conn.createStatement();
             ResultSet rs     = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    // ── READ — items overdue or due within N days ─────────────────────────────
    public List<Cookware> getDepreciationAlerts(int withinDays) throws SQLException {
        List<Cookware> list = new ArrayList<>();
        String sql = "SELECT cw.id, cw.cookware_name, cw.date_bought, cw.batch_no, " +
                     "       cw.depreciation_months, cw.purchase_cost, cw.quantity, " +
                     "       cw.condition, cw.notes, COALESCE(c.name, '') AS category " +
                     "FROM cookware cw " +
                     "LEFT JOIN cookware_categories c ON c.id = cw.category_id " +
                     "WHERE (cw.date_bought + (cw.depreciation_months || ' months')::INTERVAL)::DATE " +
                     "      <= CURRENT_DATE + INTERVAL '" + withinDays + " days' " +
                     "ORDER BY (cw.date_bought + (cw.depreciation_months || ' months')::INTERVAL)::DATE";
        try (Connection conn  = DatabaseConnection.getConnection();
             Statement stmt   = conn.createStatement();
             ResultSet rs     = stmt.executeQuery(sql)) {
            while (rs.next()) list.add(map(rs));
        }
        return list;
    }

    // ── Duplicate check ───────────────────────────────────────────────────────
    private boolean nameAndBatchExists(String name, String batchNo, int excludeId) throws SQLException {
        String sql = "SELECT 1 FROM cookware WHERE LOWER(cookware_name) = LOWER(?) AND LOWER(batch_no) = LOWER(?) AND id <> ? LIMIT 1";
        try (Connection conn      = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, batchNo != null ? batchNo : "");
            ps.setInt(3, excludeId);
            return ps.executeQuery().next();
        }
    }

    // ── CREATE ────────────────────────────────────────────────────────────────
    public void addCookware(Cookware c, Integer categoryId) throws SQLException, DuplicateNameException {
        if (nameAndBatchExists(c.getName(), c.getBatchNo(), -1))
            throw new DuplicateNameException("A cookware item named \"" + c.getName() + "\" with batch no. \"" + c.getBatchNo() + "\" already exists.");
        String sql = "INSERT INTO cookware " +
                     "(cookware_name, date_bought, batch_no, depreciation_months, " +
                     " purchase_cost, quantity, condition, notes, category_id) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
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
            if (categoryId != null) ps.setInt(9, categoryId);
            else                    ps.setNull(9, Types.INTEGER);
            ps.executeUpdate();
        }
    }

    /** Legacy overload — no category. */
    public void addCookware(Cookware c) throws SQLException, DuplicateNameException { addCookware(c, null); }

    // ── UPDATE ────────────────────────────────────────────────────────────────
    public void updateCookware(Cookware c, Integer categoryId) throws SQLException, DuplicateNameException {
        if (nameAndBatchExists(c.getName(), c.getBatchNo(), c.getId()))
            throw new DuplicateNameException("A cookware item named \"" + c.getName() + "\" with batch no. \"" + c.getBatchNo() + "\" already exists.");
        String sql = "UPDATE cookware SET " +
                     "cookware_name=?, date_bought=?, batch_no=?, " +
                     "depreciation_months=?, purchase_cost=?, quantity=?, " +
                     "condition=?, notes=?, category_id=? " +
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
            if (categoryId != null) ps.setInt(9, categoryId);
            else                    ps.setNull(9, Types.INTEGER);
            ps.setInt(10, c.getId());
            ps.executeUpdate();
        }
    }

    /** Legacy overload — sets category to NULL. */
    public void updateCookware(Cookware c) throws SQLException, DuplicateNameException { updateCookware(c, null); }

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
                rs.getString("notes"),
                rs.getString("category")
        );
    }

    private Date toSqlDate(LocalDate d) {
        return (d != null) ? Date.valueOf(d) : null;
    }
}
