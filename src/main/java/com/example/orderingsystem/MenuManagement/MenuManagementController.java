package com.example.orderingsystem.MenuManagement;

import com.example.orderingsystem.AddFood.FoodPageController;
import com.example.orderingsystem.Cache.AppCache;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.stage.Stage;

import java.util.Optional;

public class MenuManagementController {

    @FXML private ListView<Category> categoryList;
    @FXML private Label statusLabel;

    private final ObservableList<Category> categories = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        categoryList.setItems(categories);
        loadCategories();

        // Double-click to open food page
        categoryList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                Category selected = categoryList.getSelectionModel().getSelectedItem();
                if (selected != null) openFoodPage(selected);
            }
        });
    }

    private void loadCategories() {
        categories.clear();
        categories.addAll(CategoryDAO.getAllCategories());
        setStatus(categories.size() + " categor" + (categories.size() == 1 ? "y" : "ies") + " loaded.");
    }

    // ─── ADD ────────────────────────────────────────────────────────────────────

    @FXML
    private void handleAddCategory() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Add Category");
        dialog.setHeaderText("Create a new menu category");
        dialog.setContentText("Category name:");

        dialog.showAndWait().ifPresent(name -> {
            name = name.trim();
            if (!name.isEmpty()) {
                CategoryDAO.addCategory(name);
                loadCategories();
                // Push change to AppCache so OrderController auto-updates
                AppCache.getInstance().refreshCategories();
                setStatus("Category \"" + name + "\" added.");
            }
        });
    }

    // ─── RENAME ─────────────────────────────────────────────────────────────────

    @FXML
    private void handleRenameCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("No Selection", "Please select a category to rename.");
            return;
        }

        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Rename Category");
        dialog.setHeaderText("Rename \"" + selected.getName() + "\"");
        dialog.setContentText("New name:");

        dialog.showAndWait().ifPresent(newName -> {
            newName = newName.trim();
            if (!newName.isEmpty() && !newName.equals(selected.getName())) {
                CategoryDAO.renameCategory(selected.getId(), newName);
                loadCategories();
                // Push change to AppCache so OrderController auto-updates
                AppCache.getInstance().refreshCategories();
                setStatus("Category renamed to \"" + newName + "\".");
            }
        });
    }

    // ─── DELETE ─────────────────────────────────────────────────────────────────

    @FXML
    private void handleDeleteCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) {
            showWarning("No Selection", "Please select a category to delete.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Category");
        confirm.setHeaderText("Delete \"" + selected.getName() + "\"?");
        confirm.setContentText(
                "This will permanently delete the category AND all food items inside it.\nThis action cannot be undone."
        );

        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            CategoryDAO.deleteCategory(selected.getId());
            loadCategories();
            // Push change to AppCache so OrderController auto-updates
            AppCache.getInstance().refreshCategories();
            setStatus("Category \"" + selected.getName() + "\" and its foods deleted.");
        }
    }

    // ─── OPEN FOOD PAGE ─────────────────────────────────────────────────────────

    private void openFoodPage(Category category) {
        try {
            // Only one Food Page window at a time — close whichever is open
            if (FoodPageController.currentStage != null) {
                FoodPageController.currentStage.close();
                FoodPageController.currentStage = null;
            }

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/FoodPage.fxml")
            );
            Stage stage = new Stage();
            Scene scene = new Scene(loader.load());

            // ESC closes the food page
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) stage.close();
            });

            stage.setScene(scene);
            stage.setTitle("Foods — " + category.getName());

            FoodPageController controller = loader.getController();
            controller.setCategory(category);

            FoodPageController.currentStage = stage;
            stage.setOnHidden(e -> {
                if (FoodPageController.currentStage == stage) FoodPageController.currentStage = null;
            });

            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Cannot open Food Page.").show();
        }
    }

    // ─── HELPERS ────────────────────────────────────────────────────────────────

    private void setStatus(String message) {
        if (statusLabel != null) statusLabel.setText(message);
    }

    private void showWarning(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.WARNING);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }
}