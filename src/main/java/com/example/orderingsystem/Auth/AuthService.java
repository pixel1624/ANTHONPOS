package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Database.DatabaseConnection;

import java.sql.*;

public class AuthService {

    public enum LoginResult {
        SUCCESS,
        INVALID_CREDENTIALS,
        DATABASE_ERROR
    }

    public LoginResult login(String email, String password) {
        email = email.trim().toLowerCase();

        try (Connection conn = DatabaseConnection.getConnection()) {
            String sql = "SELECT id, email, role, approved, password FROM users WHERE LOWER(email) = ?";
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, email);
                ResultSet rs = ps.executeQuery();

                if (rs.next()) {
                    boolean approved     = rs.getBoolean("approved");
                    String storedPassword = rs.getString("password");
                    String role          = rs.getString("role");
                    String id            = rs.getString("id");

                    if (!approved) {
                        return LoginResult.INVALID_CREDENTIALS;
                    }

                    if (storedPassword == null || !storedPassword.equals(password)) {
                        return LoginResult.INVALID_CREDENTIALS;
                    }

                    SessionManager session = SessionManager.getInstance();
                    session.setEmail(rs.getString("email"));
                    session.setRole(role);
                    session.setUserId(id);
                    return LoginResult.SUCCESS;
                }
            }

        } catch (SQLException e) {
            e.printStackTrace();
            return LoginResult.DATABASE_ERROR;
        }

        return LoginResult.INVALID_CREDENTIALS;
    }
}