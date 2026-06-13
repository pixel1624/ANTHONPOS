package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

public class UserManagementService {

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

    /** Load all approved users. */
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
     * Add a brand new user directly (admin action).
     * Returns false if the email already exists.
     */
    public boolean addUser(String email, String password, String role) {
        // Check for duplicate
        String checkSql = "SELECT id FROM users WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement check = conn.prepareStatement(checkSql)) {
            check.setString(1, email);
            ResultSet rs = check.executeQuery();
            if (rs.next()) return false; // already exists
        } catch (SQLException e) {
            e.printStackTrace();
            return false;
        }

        String insertSql = "INSERT INTO users (email, password, role, approved) VALUES (?, ?, ?, true)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(insertSql)) {
            ps.setString(1, email.trim().toLowerCase());
            ps.setString(2, password);
            ps.setString(3, role);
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