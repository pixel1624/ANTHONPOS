package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Auth.AuthService.LoginResult;
import com.example.orderingsystem.concurrent.StartupService;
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
 * PHASE 2 + PHASE 10 — Updated LoginController
 *
 * Changes from original:
 *
 * 1. After a successful login, instead of opening MainApp immediately,
 *    we call StartupService.preloadAfterLogin() which:
 *      a. Shows "Loading…" state on the login button
 *      b. Loads AppCache (categories, inventory, packaging, packages)
 *         on a background thread
 *      c. Opens the main window on the FX thread only after the cache is warm
 *
 *    This means the first navigation to Inventory / Orders / Reservation
 *    will be instant because the data is already in memory.
 *
 * 2. The auth check itself already ran on a background Thread (original code).
 *    This is preserved unchanged.
 *
 * Everything else (UI, error messages, Google button stub) is identical.
 */
public class LoginController {

    @FXML private TextField     emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label         messageLabel;
    @FXML private Button        loginButton;

    private final AuthService authService = new AuthService();

    @FXML
    public void initialize() {
        messageLabel.setText("");

        emailField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) handleLogin();
        });
        passwordField.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER) handleLogin();
        });
    }

    @FXML
    private void handleLogin() {
        String email    = emailField.getText().trim();
        String password = passwordField.getText();

        if (email.isEmpty() || password.isEmpty()) {
            showMessage("Please enter your email and password.", "red");
            return;
        }

        loginButton.setDisable(true);
        showMessage("Signing in…", "#E7E7E7");

        // Phase 2: auth check runs on background thread (preserved from original)
        new Thread(() -> {
            LoginResult result = authService.login(email, password);
            Platform.runLater(() -> {
                switch (result) {
                    case SUCCESS -> preloadThenOpen();
                    case INVALID_CREDENTIALS -> {
                        loginButton.setDisable(false);
                        showMessage("Invalid email or password.", "red");
                    }
                }
            });
        }, "POS-AuthThread").start();
    }

    /**
     * Phase 10: After successful authentication, preload the AppCache on a
     * background thread before opening the main window.
     *
     * The user sees "Loading app data…" during the ~1-3 second cache warm-up.
     * Once done, openMainApp() is called on the FX thread.
     *
     * If preloading fails (network blip), we still open the app — the cache
     * will populate lazily on first use.
     */
    private void preloadThenOpen() {
        showMessage("Loading app data…", "#E7E7E7");

        StartupService.preloadAfterLogin(
                this::openMainApp,                          // onComplete (FX thread)
                ex -> {                                     // onError (FX thread)
                    System.err.println("[Login] Preload failed: " + ex.getMessage());
                    openMainApp(); // Open anyway — cache will load lazily
                }
        );
    }

    @FXML
    private void handleGoogleLogin() {
        showMessage("Google Sign-In is not configured yet.", "#6b7280");
    }

    private void openMainApp() {
        try {
            URL mainLayoutUrl = LoginController.class
                    .getResource("/com/example/orderingsystem/Home/MainLayout.fxml");

            if (mainLayoutUrl == null) {
                showMessage("Error: Cannot find MainLayout.fxml.", "red");
                loginButton.setDisable(false);
                return;
            }

            FXMLLoader loader = new FXMLLoader(mainLayoutUrl);
            Parent root = loader.load();

            Stage stage = (Stage) loginButton.getScene().getWindow();
            stage.setResizable(true);
            stage.setScene(new Scene(root, 1280, 760));
            stage.setTitle("POS System");
            stage.setMaximized(true);
            stage.centerOnScreen();
            stage.show();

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