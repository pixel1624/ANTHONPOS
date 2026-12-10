package com.example.orderingsystem.Reservation;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class PackageRequirementDAO {

    public static class Requirement {
        public int id;
        public int packageId;
        public int categoryId;
        public String categoryName; // populated on read via JOIN, for display
        public int quantityRequired;

        public Requirement(int id, int packageId, int categoryId,
                           String categoryName, int quantityRequired) {
            this.id               = id;
            this.packageId         = packageId;
            this.categoryId        = categoryId;
            this.categoryName      = categoryName;
            this.quantityRequired  = quantityRequired;
        }
    }

    /** Returns all requirements for a given package, joined with category name. */
    public static List<Requirement> getRequirementsForPackage(int packageId) {
        List<Requirement> list = new ArrayList<>();
        String sql =
                "SELECT pr.id, pr.package_id, pr.category_id, c.name AS category_name, " +
                        "pr.quantity_required " +
                        "FROM package_requirements pr " +
                        "JOIN categories c ON c.id = pr.category_id " +
                        "WHERE pr.package_id = ? " +
                        "ORDER BY c.name ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, packageId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                list.add(new Requirement(
                        rs.getInt("id"),
                        rs.getInt("package_id"),
                        rs.getInt("category_id"),
                        rs.getString("category_name"),
                        rs.getInt("quantity_required")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /** Adds a single requirement row. */
    public static boolean addRequirement(int packageId, int categoryId, int quantityRequired) {
        String sql = "INSERT INTO package_requirements (package_id, category_id, quantity_required) " +
                "VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, packageId);
            ps.setInt(2, categoryId);
            ps.setInt(3, quantityRequired);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Deletes a single requirement row by its own id. */
    public static boolean deleteRequirement(int requirementId) {
        String sql = "DELETE FROM package_requirements WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, requirementId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Removes ALL requirement rows for a package — used before re-saving the full set on edit. */
    public static boolean clearRequirementsForPackage(int packageId) {
        String sql = "DELETE FROM package_requirements WHERE package_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, packageId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Replaces all requirements for a package in one call: clears existing rows,
     * then inserts the new set. Used by the Package Management "Save" action so
     * the admin UI can just pass the full current list without diffing manually.
     */
    public static boolean replaceRequirementsForPackage(int packageId, List<int[]> categoryIdAndQty) {
        String deleteSql = "DELETE FROM package_requirements WHERE package_id = ?";
        String insertSql = "INSERT INTO package_requirements (package_id, category_id, quantity_required) " +
                "VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement del = conn.prepareStatement(deleteSql)) {
                    del.setInt(1, packageId);
                    del.executeUpdate();
                }
                try (PreparedStatement ins = conn.prepareStatement(insertSql)) {
                    for (int[] pair : categoryIdAndQty) {
                        ins.setInt(1, packageId);
                        ins.setInt(2, pair[0]); // category_id
                        ins.setInt(3, pair[1]); // quantity_required
                        ins.addBatch();
                    }
                    if (!categoryIdAndQty.isEmpty()) ins.executeBatch();
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                try {
                    conn.rollback();
                } catch (SQLException rollbackEx) {
                    rollbackEx.printStackTrace();
                }
                e.printStackTrace();
                return false;
            } finally {
                try {
                    conn.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {}
            }
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}