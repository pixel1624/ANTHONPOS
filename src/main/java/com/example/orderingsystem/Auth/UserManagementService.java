package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Service for admin user management operations.
 */
public class UserManagementService {

    // ── Model class for pending user rows ────────────────────────
    public static class PendingUser {
        public String id;
        public String email;
        public String requestDate;

        public PendingUser(String id, String email, String requestDate) {
            this.id          = id;
            this.email       = email;
            this.requestDate = requestDate;
        }
    }

    // ── Model class for approved user rows ───────────────────────
    public static class ApprovedUser {
        public String id;
        public String email;
        public String role;
        public String createdAt;

        public ApprovedUser(String id, String email, String role, String createdAt) {
            this.id        = id;
            this.email     = email;
            this.role      = role;
            this.createdAt = createdAt;
        }
    }

    /** Load all records from pending_users table. */
    public List<PendingUser> getAllPendingUsers() {
        List<PendingUser> list = new ArrayList<>();
        String sql = "SELECT id, email, request_date FROM pending_users ORDER BY request_date ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new PendingUser(
                        rs.getString("id"),
                        rs.getString("email"),
                        rs.getString("request_date")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /** Load all approved users (excluding the super admin for display clarity). */
    public List<ApprovedUser> getAllApprovedUsers() {
        List<ApprovedUser> list = new ArrayList<>();
        String sql = "SELECT id, email, role, created_at FROM users WHERE approved = true ORDER BY created_at ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                list.add(new ApprovedUser(
                        rs.getString("id"),
                        rs.getString("email"),
                        rs.getString("role"),
                        rs.getString("created_at")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return list;
    }

    /**
     * Approve a pending user:
     * 1. Insert into users with given role, approved=true, password=email (they must change later or admin sets it)
     * 2. Remove from pending_users
     */
    public boolean approveUser(String pendingEmail, String role, String tempPassword) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);

            // Insert into users
            String insertSql = "INSERT INTO users (email, password, role, approved) VALUES (?, ?, ?, true)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, pendingEmail);
                ps.setString(2, tempPassword);
                ps.setString(3, role);
                ps.executeUpdate();
            }

            // Remove from pending_users
            String deleteSql = "DELETE FROM pending_users WHERE LOWER(email) = LOWER(?)";
            try (PreparedStatement ps = conn.prepareStatement(deleteSql)) {
                ps.setString(1, pendingEmail);
                ps.executeUpdate();
            }

            conn.commit();
            return true;

        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Reject a pending user — just deletes from pending_users. */
    public boolean rejectUser(String pendingEmail) {
        String sql = "DELETE FROM pending_users WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, pendingEmail);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Delete an approved user. */
    public boolean deleteUser(String userId) {
        String sql = "DELETE FROM users WHERE id = CAST(? AS UUID)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, userId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }

    /** Change the role of an approved user. */
    public boolean changeRole(String userId, String newRole) {
        String sql = "UPDATE users SET role = ? WHERE id = CAST(? AS UUID)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, newRole);
            ps.setString(2, userId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }
    }
}