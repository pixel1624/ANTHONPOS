package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Auth.UserManagementService.ApprovedUser;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.stage.Stage;

import java.net.URL;
import java.util.List;
import java.util.Optional;

public class UserManagementController {

    @FXML private VBox  approvedList;
    @FXML private Label approvedCountLabel;

    private final UserManagementService service = new UserManagementService();

    @FXML
    public void initialize() {
        refresh();
    }

    @FXML
    public void refresh() {
        loadApproved();
    }

    // ── ADD USER ──────────────────────────────────────────────────

    @FXML
    private void handleAddUser() {
        // Step 1: Email
        TextInputDialog emailDialog = new TextInputDialog();
        emailDialog.setTitle("Add User");
        emailDialog.setHeaderText("Create a new user account");
        emailDialog.setContentText("Email address:");
        applyDialogIcon(emailDialog, "Add.png");

        Optional<String> emailOpt = emailDialog.showAndWait();
        if (emailOpt.isEmpty() || emailOpt.get().trim().isEmpty()) return;
        String email = emailOpt.get().trim();

        // Step 2: Password
        TextInputDialog passDialog = new TextInputDialog();
        passDialog.setTitle("Set Password");
        passDialog.setHeaderText("Set password for " + email);
        passDialog.setContentText("Password:");
        applyDialogIcon(passDialog, "Add.png");

        Optional<String> passOpt = passDialog.showAndWait();
        if (passOpt.isEmpty() || passOpt.get().trim().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Password cannot be empty.");
            return;
        }
        String password = passOpt.get().trim();

        // Step 3: Role
        ChoiceDialog<String> roleDialog = new ChoiceDialog<>("regular", "regular", "admin");
        roleDialog.setTitle("Assign Role");
        roleDialog.setHeaderText("Select role for " + email);
        roleDialog.setContentText("Role:");
        applyDialogIcon(roleDialog, "Add.png");

        Optional<String> roleOpt = roleDialog.showAndWait();
        if (roleOpt.isEmpty()) return;
        String role = roleOpt.get();

        boolean ok = service.addUser(email, password, role);
        if (ok) {
            showAlert(Alert.AlertType.INFORMATION,
                    "User added successfully!\n\nEmail: " + email + "\nRole: " + role);
            refresh();
        } else {
            showAlert(Alert.AlertType.ERROR,
                    "Failed to add user. The email may already exist.");
        }
    }

    // ── APPROVED USERS ────────────────────────────────────────────

    private void loadApproved() {
        approvedList.getChildren().clear();
        List<ApprovedUser> list = service.getAllApprovedUsers();

        if (approvedCountLabel != null)
            approvedCountLabel.setText(list.size() + " users");

        if (list.isEmpty()) {
            Label empty = new Label("No users yet. Use the Add User button to create one.");
            empty.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 12px; -fx-padding: 10;");
            approvedList.getChildren().add(empty);
            return;
        }

        for (ApprovedUser user : list) {
            approvedList.getChildren().add(buildApprovedCard(user));
        }
    }

    private HBox buildApprovedCard(ApprovedUser user) {
        HBox card = new HBox(10);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(10, 14, 10, 14));
        card.setStyle(
                "-fx-background-color: #1a1a2e;" +
                        "-fx-border-color: #2d2d4e;" +
                        "-fx-border-width: 1;" +
                        "-fx-border-radius: 8;" +
                        "-fx-background-radius: 8;");

        String roleColor = "admin".equals(user.role) ? "#4a6cf7" : "#22c55e";
        Label roleTag = new Label(user.role.toUpperCase());
        roleTag.setStyle(
                "-fx-font-size: 9px; -fx-font-weight: bold; -fx-padding: 2 6;" +
                        "-fx-background-radius: 4; -fx-background-color: " + roleColor + ";" +
                        "-fx-text-fill: white;");

        Label emailLabel = new Label(user.email);
        emailLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #e2e8f0;");
        HBox.setHgrow(emailLabel, Priority.ALWAYS);

        String dateDisplay = user.createdAt != null && user.createdAt.length() > 10
                ? user.createdAt.substring(0, 10)
                : (user.createdAt != null ? user.createdAt : "—");
        Label dateLabel = new Label("Joined: " + dateDisplay);
        dateLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #6b7280;");

        boolean isSuperAdmin = "lizardoethan@gmail.com".equalsIgnoreCase(user.email);

        Button changeRoleBtn = new Button("Change Role");
        changeRoleBtn.setStyle(
                "-fx-background-color: #f59e0b; -fx-text-fill: white;" +
                        "-fx-font-size: 10px; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 5 10;");
        changeRoleBtn.setDisable(isSuperAdmin);
        changeRoleBtn.setOnAction(e -> handleChangeRole(user));

        Button deleteBtn = new Button("Remove");
        deleteBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white;" +
                        "-fx-font-size: 10px; -fx-background-radius: 5; -fx-cursor: hand; -fx-padding: 5 10;");
        deleteBtn.setDisable(isSuperAdmin);
        deleteBtn.setOnAction(e -> handleDeleteUser(user));

        card.getChildren().addAll(roleTag, emailLabel, dateLabel, changeRoleBtn, deleteBtn);
        return card;
    }

    private void handleChangeRole(ApprovedUser user) {
        String current = user.role;
        String newRole = "admin".equals(current) ? "regular" : "admin";

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Change Role");
        confirm.setHeaderText("Change role of " + user.email);
        confirm.setContentText("Change from " + current + " → " + newRole + "?");
        applyDialogIcon(confirm, "Role.png");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean ok = service.changeRole(user.id, newRole);
            if (ok) { refresh(); }
            else { showAlert(Alert.AlertType.ERROR, "Failed to change role."); }
        }
    }

    private void handleDeleteUser(ApprovedUser user) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Remove User");
        confirm.setHeaderText("Remove " + user.email + "?");
        confirm.setContentText("This will delete their account permanently.");
        applyDialogIcon(confirm, "Remove.png");

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean ok = service.deleteUser(user.id);
            if (ok) { refresh(); }
            else { showAlert(Alert.AlertType.ERROR, "Failed to delete user."); }
        }
    }

    private void showAlert(Alert.AlertType type, String msg) {
        Alert alert = new Alert(type);
        alert.setHeaderText(null);
        alert.setContentText(msg);
        alert.showAndWait();
    }

    // ── DIALOG WINDOW ICON ────────────────────────────────────────

    private void applyDialogIcon(Dialog<?> dialog, String iconFileName) {
        URL iconUrl = getClass().getResource(
                "/com/example/orderingsystem/Zeny's & Kids Cuisine Image/" + iconFileName
        );

        if (iconUrl == null) {
            System.err.println("Dialog icon not found: " + iconFileName);
            return;
        }

        dialog.setOnShown(event -> Platform.runLater(() -> {
            if (dialog.getDialogPane().getScene() != null
                    && dialog.getDialogPane().getScene().getWindow() instanceof Stage stage) {
                stage.getIcons().setAll(new Image(iconUrl.toExternalForm()));
            }
        }));
    }
}