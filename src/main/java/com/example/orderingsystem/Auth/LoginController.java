package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Auth.AuthService.LoginResult;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;

import java.net.URL;

public class LoginController {

    @FXML private TextField     emailField;
    @FXML private PasswordField passwordField;
    @FXML private Label         messageLabel;
    @FXML private Button        loginButton;

    private final AuthService authService = new AuthService();

    @FXML
    public void initialize() {
        messageLabel.setText("");

        // Press Enter from either field to trigger login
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
        showMessage("Signing in...", "#4a6cf7");

        new Thread(() -> {
            LoginResult result = authService.login(email, password);
            Platform.runLater(() -> {
                loginButton.setDisable(false);
                switch (result) {
                    case SUCCESS            -> openMainApp();
                    case PENDING            -> showMessage(
                            "Your account is still waiting for administrator approval.", "orange");
                    case SUBMITTED          -> showMessage(
                            "Your access request has been submitted. Please wait for administrator approval.", "#4a6cf7");
                    case INVALID_CREDENTIALS -> showMessage(
                            "Invalid email or password.", "red");
                }
            });
        }).start();
    }

    // Called by the "Continue with Google" button in FXML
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
            showMessage("Failed to open application: " + e.getMessage(), "red");
        }
    }

    private void showMessage(String text, String color) {
        messageLabel.setText(text);
        messageLabel.setStyle("-fx-text-fill: " + color + "; -fx-font-size: 12px; -fx-wrap-text: true;");
    }
}