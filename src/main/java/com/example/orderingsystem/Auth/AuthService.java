package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;

/**
 * All authentication logic lives here — no UI code.
 */
public class AuthService {

    public enum LoginResult {
        SUCCESS,
        PENDING,
        SUBMITTED,   // just inserted into pending_users
        INVALID_CREDENTIALS
    }

    /**
     * Main login method.
     * Returns a LoginResult and — on SUCCESS — populates SessionManager.
     */
    public LoginResult login(String email, String password) {
        email = email.trim().toLowerCase();

        // ── 1. Check users table ─────────────────────────────────
        try (Connection conn = DatabaseConnection.getConnection()) {

            String sql = "SELECT id, email, role, approved, password FROM users WHERE LOWER(email) = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                ResultSet rs = ps.executeQuery();

                if (rs.next()) {
                    boolean approved = rs.getBoolean("approved");
                    String storedPassword = rs.getString("password");
                    String role  = rs.getString("role");
                    String id    = rs.getString("id");

                    if (!approved) {
                        // Account exists but not approved (edge case)
                        return LoginResult.PENDING;
                    }

                    if (!storedPassword.equals(password)) {
                        return LoginResult.INVALID_CREDENTIALS;
                    }

                    // ── SUCCESS: populate session ─────────────────
                    SessionManager session = SessionManager.getInstance();
                    session.setEmail(rs.getString("email"));
                    session.setRole(role);
                    session.setUserId(id);
                    return LoginResult.SUCCESS;
                }
            }

            // ── 2. Not in users — check pending_users ─────────────
            String pendingSql = "SELECT id FROM pending_users WHERE LOWER(email) = ?";
            try (PreparedStatement ps = conn.prepareStatement(pendingSql)) {
                ps.setString(1, email);
                ResultSet rs = ps.executeQuery();
                if (rs.next()) {
                    return LoginResult.PENDING;
                }
            }

            // ── 3. Brand new — insert into pending_users ──────────
            String insertSql = "INSERT INTO pending_users (email) VALUES (?)";
            try (PreparedStatement ps = conn.prepareStatement(insertSql)) {
                ps.setString(1, email);
                ps.executeUpdate();
            }
            return LoginResult.SUBMITTED;

        } catch (SQLException e) {
            e.printStackTrace();
            return LoginResult.INVALID_CREDENTIALS;
        }
    }
}