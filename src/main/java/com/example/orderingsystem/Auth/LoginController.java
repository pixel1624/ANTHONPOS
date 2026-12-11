package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Auth.AuthService.LoginResult;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.concurrent.BackgroundRefreshService;
import com.example.orderingsystem.concurrent.StartupService;
import com.example.orderingsystem.realtime.SupabaseRealtimeService;
import com.example.orderingsystem.HelloApplication;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;

import java.net.URL;

/**
 * Updated LoginController.
 *
 * After successful login:
 *  1. StartupService.preloadAfterLogin() warms the AppCache (Phase 10).
 *  2. BackgroundRefreshService.start() begins polling (Phase 1).
 *  3. SupabaseRealtimeService.connect() opens the WebSocket (Phase 3).
 *     If Realtime is not configured, it silently falls back to polling.
 */
public class LoginController {

    @FXML private TextField     emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label         messageLabel;
    @FXML private Button        loginButton;

    private final AuthService authService = new AuthService();
    String version = HelloApplication.CURRENT_VERSION;

    @FXML
    public void initialize() {
        messageLabel.setText("");
        emailField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) handleLogin();
        });
        passwordField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) handleLogin();
        });

        // Warm up HikariCP connection pool in the background while the user types
        Thread warmup = new Thread(() -> {
            try (var ignored = DatabaseConnection.getConnection()) {
                // pool is now warm
            } catch (Throwable ignored) {}
        }, "POS-PoolWarmup");
        warmup.setDaemon(true);
        warmup.start();
    }

    @FXML
    private void handleLogin() {
        if (loginButton.isDisabled()) return;
        String email    = emailField.getText().trim();
        String password = passwordField.getText();

        if (email.isEmpty() || password.isEmpty()) {
            showMessage("Please enter your email and password.", "red");
            return;
        }

        loginButton.setDisable(true);
        showMessage("Signing in…", "#E7E7E7");

        Thread authThread = new Thread(() -> {
            try {
                LoginResult result = authService.login(email, password);
                Platform.runLater(() -> {
                    switch (result) {
                        case SUCCESS             -> preloadThenOpen();
                        case INVALID_CREDENTIALS -> {
                            loginButton.setDisable(false);
                            showMessage("Invalid email or password.", "red");
                        }
                        case DATABASE_ERROR      -> {
                            loginButton.setDisable(false);
                            showMessage("Cannot connect to database. Check internet or db.properties.", "red");
                        }
                    }
                });
            } catch (Throwable t) {
                t.printStackTrace();
                String err = (t.getMessage() != null && !t.getMessage().isBlank())
                        ? t.getMessage()
                        : t.getClass().getSimpleName();
                Platform.runLater(() -> {
                    loginButton.setDisable(false);
                    showMessage("Database error: " + err, "red");
                });
            }
        }, "POS-AuthThread");
        authThread.setDaemon(true);
        authThread.start();
    }

    private void preloadThenOpen() {
        showMessage("Loading app data…", "#E7E7E7");
        StartupService.preloadAfterLogin(
                this::openMainApp,
                ex -> {
                    System.err.println("[Login] Preload failed: " + ex.getMessage());
                    openMainApp(); // open anyway — cache loads lazily
                }
        );
    }

    @FXML
    private void handleGoogleLogin() {
        showMessage("Google Sign-In is not configured yet.", "#6b7280");
    }

    private void openMainApp() {
        try {
            URL url = LoginController.class
                    .getResource("/com/example/orderingsystem/Home/MainLayout.fxml");

            if (url == null) {
                showMessage("Error: Cannot find MainLayout.fxml.", "red");
                loginButton.setDisable(false);
                return;
            }

            FXMLLoader loader = new FXMLLoader(url);
            Parent root = loader.load();

            Stage stage = (Stage) loginButton.getScene().getWindow();
            stage.setResizable(true);
            stage.setScene(new Scene(root, 1280, 760));
            stage.setTitle("Zeny's Cuisine " + "Version: " + version);
            stage.setMaximized(true);
            stage.centerOnScreen();
            stage.show();

            // Phase 1: start background polling
            BackgroundRefreshService.getInstance().start();

            // Phase 3: connect to Supabase Realtime (non-fatal if not configured)
            Thread realtimeThread = new Thread(
                    SupabaseRealtimeService.getInstance()::connect,
                    "POS-RealtimeConnect");
            realtimeThread.setDaemon(true);
            realtimeThread.start();

        } catch (Exception e) {
            e.printStackTrace();
            loginButton.setDisable(false);
            showMessage("Failed to open application: " + e.getMessage(), "red");
        }
    }

    private void showMessage(String text, String color) {
        messageLabel.setText(text);
        messageLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 12px; -fx-wrap-text: true;");
    }
}
