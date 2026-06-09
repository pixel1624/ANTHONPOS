package com.example.orderingsystem.Auth;

import com.example.orderingsystem.Auth.UserManagementService.ApprovedUser;
import com.example.orderingsystem.Auth.UserManagementService.PendingUser;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Optional;

public class UserManagementController {

    @FXML private VBox pendingList;
    @FXML private VBox approvedList;
    @FXML private Label pendingCountLabel;
    @FXML private Label approvedCountLabel;

    private final UserManagementService service = new UserManagementService();

    @FXML
    public void initialize() {
        refresh();
    }

    @FXML
    public void refresh() {
        loadPending();
        loadApproved();
    }

    // ── PENDING USERS ─────────────────────────────────────────────

    private void loadPending() {
        pendingList.getChildren().clear();
        List<PendingUser> list = service.getAllPendingUsers();

        if (pendingCountLabel != null)
            pendingCountLabel.setText(list.size() + " pending");

        if (list.isEmpty()) {
            Label empty = new Label("No pending access requests.");
            empty.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 12px; -fx-padding: 10;");
            pendingList.getChildren().add(empty);
            return;
        }

        for (PendingUser user : list) {
            pendingList.getChildren().add(buildPendingCard(user));
        }
    }

    private HBox buildPendingCard(PendingUser user) {
        HBox card = new HBox(10);
        card.setAlignment(Pos.CENTER_LEFT);
        card.setPadding(new Insets(10, 14, 10, 14));
        card.setStyle(
                "-fx-background-color: #1a1a2e;" +
                        "-fx-border-color: #2d2d4e;" +
                        "-fx-border-width: 1;" +
                        "-fx-border-radius: 8;" +
                        "-fx-background-radius: 8;");

        Label emailLabel = new Label(user.email);
        emailLabel.setStyle("-fx-font-size: 13px; -fx-text-fill: #e2e8f0; -fx-font-weight: bold;");
        HBox.setHgrow(emailLabel, Priority.ALWAYS);

        String dateDisplay = user.requestDate != null && user.requestDate.length() > 10
                ? user.requestDate.substring(0, 10)
                : (user.requestDate != null ? user.requestDate : "—");
        Label dateLabel = new Label(dateDisplay);
        dateLabel.setStyle("-fx-font-size: 11px; -fx-text-fill: #6b7280;");

        Button approveBtn = new Button("✔ Approve");
        approveBtn.setStyle(
                "-fx-background-color: #22c55e; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px;" +
                        "-fx-background-radius: 6; -fx-cursor: hand; -fx-padding: 6 12;");
        approveBtn.setOnAction(e -> handleApprove(user));

        Button rejectBtn = new Button("✖ Reject");
        rejectBtn.setStyle(
                "-fx-background-color: #ef4444; -fx-text-fill: white;" +
                        "-fx-font-weight: bold; -fx-font-size: 11px;" +
                        "-fx-background-radius: 6; -fx-cursor: hand; -fx-padding: 6 12;");
        rejectBtn.setOnAction(e -> handleReject(user));

        card.getChildren().addAll(emailLabel, dateLabel, approveBtn, rejectBtn);
        return card;
    }

    private void handleApprove(PendingUser user) {
        // Ask for role
        ChoiceDialog<String> roleDialog = new ChoiceDialog<>("regular", "regular", "admin");
        roleDialog.setTitle("Assign Role");
        roleDialog.setHeaderText("Approve: " + user.email);
        roleDialog.setContentText("Select role:");
        Optional<String> roleChoice = roleDialog.showAndWait();
        if (roleChoice.isEmpty()) return;

        String role = roleChoice.get();

        // Ask for temporary password
        TextInputDialog passDialog = new TextInputDialog();
        passDialog.setTitle("Set Password");
        passDialog.setHeaderText("Set a temporary password for " + user.email);
        passDialog.setContentText("Password:");
        Optional<String> passChoice = passDialog.showAndWait();
        if (passChoice.isEmpty() || passChoice.get().trim().isEmpty()) {
            showAlert(Alert.AlertType.WARNING, "Password cannot be empty.");
            return;
        }

        String tempPassword = passChoice.get().trim();
        boolean ok = service.approveUser(user.email, role, tempPassword);

        if (ok) {
            showAlert(Alert.AlertType.INFORMATION,
                    user.email + " approved as " + role + ".\nTemporary password: " + tempPassword);
            refresh();
        } else {
            showAlert(Alert.AlertType.ERROR, "Failed to approve user.");
        }
    }

    private void handleReject(PendingUser user) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Reject User");
        confirm.setHeaderText("Reject " + user.email + "?");
        confirm.setContentText("This will permanently remove their access request.");
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            boolean ok = service.rejectUser(user.email);
            if (ok) {
                showAlert(Alert.AlertType.INFORMATION, user.email + " has been rejected.");
                refresh();
            } else {
                showAlert(Alert.AlertType.ERROR, "Failed to reject user.");
            }
        }
    }

    // ── APPROVED USERS ────────────────────────────────────────────

    private void loadApproved() {
        approvedList.getChildren().clear();
        List<ApprovedUser> list = service.getAllApprovedUsers();

        if (approvedCountLabel != null)
            approvedCountLabel.setText(list.size() + " users");

        if (list.isEmpty()) {
            Label empty = new Label("No approved users yet.");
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

        // Protect the super admin account from changes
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
        confirm.setContentText("This will delete their account. They will need to request access again.");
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
}