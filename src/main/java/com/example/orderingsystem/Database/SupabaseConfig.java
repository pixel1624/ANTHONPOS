package com.example.orderingsystem.Database;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Loads Supabase-specific configuration (Realtime URL + anon key).
 * These are separate from the JDBC credentials since Realtime uses
 * the WebSocket API, not JDBC.
 */
public final class SupabaseConfig {

    private static final String realtimeUrl;
    private static final String anonKey;

    static {
        Properties props = new Properties();
        try (InputStream in = SupabaseConfig.class
                .getClassLoader()
                .getResourceAsStream("db.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            // Non-fatal — Realtime will simply not connect
            System.err.println("[SupabaseConfig] Could not load db.properties: " + e.getMessage());
        }

        realtimeUrl = props.getProperty("SUPABASE_REALTIME_URL",
                System.getenv("SUPABASE_REALTIME_URL"));
        anonKey     = props.getProperty("SUPABASE_ANON_KEY",
                System.getenv("SUPABASE_ANON_KEY"));
    }

    public static String getRealtimeUrl() { return realtimeUrl; }
    public static String getAnonKey()     { return anonKey;     }

    public static boolean isConfigured() {
        return realtimeUrl != null && !realtimeUrl.isBlank()
                && anonKey     != null && !anonKey.isBlank()
                && !anonKey.equals("your_supabase_anon_key_here");
    }

    private SupabaseConfig() {}
}
