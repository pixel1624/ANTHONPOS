package com.example.orderingsystem.Auth;

/**
 * Singleton that stores the currently logged-in user for the session.
 */
public class SessionManager {

    private static SessionManager instance;

    private String email;
    private String role;
    private String userId;

    private SessionManager() {}

    public static SessionManager getInstance() {
        if (instance == null) {
            instance = new SessionManager();
        }
        return instance;
    }

    // ── Setters ──────────────────────────────────────────────────
    public void setEmail(String email)   { this.email  = email;  }
    public void setRole(String role)     { this.role   = role;   }
    public void setUserId(String userId) { this.userId = userId; }

    // ── Getters ──────────────────────────────────────────────────
    public String getEmail()  { return email;  }
    public String getRole()   { return role;   }
    public String getUserId() { return userId; }

    // ── Role helpers ─────────────────────────────────────────────
    public boolean isAdmin()   { return "admin".equalsIgnoreCase(role);   }
    public boolean isRegular() { return "regular".equalsIgnoreCase(role); }

    // ── Clear on logout ──────────────────────────────────────────
    public void clear() {
        email  = null;
        role   = null;
        userId = null;
    }
}