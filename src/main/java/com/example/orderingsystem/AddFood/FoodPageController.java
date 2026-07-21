package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.MenuManagement.CategoryDAO;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.input.KeyCode;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;
import java.util.stream.Collectors;

public class FoodPageController {

    @FXML private Label     categoryLabel;
    @FXML private TableView<MenuItem> foodTable;
    @FXML private TableColumn<MenuItem, String> nameCol;
    @FXML private TableColumn<MenuItem, Double> ingredientCostCol;
    @FXML private TableColumn<MenuItem, Double> sellingPriceCol;

    // ── Move-to-category controls ──────────────────────────────────────────
    @FXML private ComboBox<Category> moveCategoryCombo;
    @FXML private Button moveCategoryBtn;

    private final ObservableList<MenuItem> foodList = FXCollections.observableArrayList();
    private Category currentCategory;

    // ── Singleton window tracking ────────────────────────────────────────────
    // Only one Food Page window should ever be open. Callers (ManagementController /
    // MenuManagementController) check/close this before opening a new one.
    public static Stage currentStage;

    @FXML
    public void initialize() {
        // Inline rename: double-click a food name to edit it
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        nameCol.setCellFactory(col -> new EditableNameCell());

        ingredientCostCol.setCellValueFactory(new PropertyValueFactory<>("ingredientCost"));
        ingredientCostCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("PHP %.2f", v));
            }
        });

        sellingPriceCol.setCellValueFactory(new PropertyValueFactory<>("sellingPrice"));
        sellingPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("PHP %.2f", v));
                if (!empty) setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                else setStyle("");
            }
        });

        foodTable.setItems(foodList);
        foodTable.setEditable(true);

        // Hook ESC once the scene is assigned (not available during initialize)
        categoryLabel.sceneProperty().addListener((obs, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.setOnKeyPressed(e -> {
                    if (e.getCode() == KeyCode.ESCAPE) closeStage();
                });
            }
        });
    }

    public void setCategory(Category category) {
        this.currentCategory = category;
        categoryLabel.setText(category.getName());
        loadFoods();
        populateMoveCategoryCombo();
    }

    private void loadFoods() {
        if (currentCategory == null) return;
        foodList.clear();
        foodList.addAll(FoodDAO.getFoodsByCategory(currentCategory.getId()));
    }

    private void populateMoveCategoryCombo() {
        if (moveCategoryCombo == null || currentCategory == null) return;
        List<Category> others = CategoryDAO.getAllCategories().stream()
                .filter(c -> c.getId() != currentCategory.getId())
                .collect(Collectors.toList());
        moveCategoryCombo.setItems(FXCollections.observableArrayList(others));
        moveCategoryCombo.setValue(null);
    }

    // ── Move selected food to a different category ───────────────────────────

    @FXML
    private void handleMoveToCategory() {
        MenuItem selected = foodTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING, "Please select a food item to move.").show();
            return;
        }
        Category target = moveCategoryCombo.getValue();
        if (target == null) {
            new Alert(Alert.AlertType.WARNING, "Please choose a destination category first.").show();
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Move Food Item");
        confirm.setHeaderText("Move \"" + selected.getName() + "\" to \"" + target.getName() + "\"?");
        confirm.setContentText("This will change the category of this food item. Its recipe, cost, and price stay the same.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                boolean success = FoodDAO.updateFoodCategory(selected.getId(), target.getId());
                if (success) {
                    loadFoods(); // item now belongs elsewhere so it disappears from this list
                    moveCategoryCombo.setValue(null);
                } else {
                    new Alert(Alert.AlertType.ERROR, "Failed to move food item.").show();
                }
            }
        });
    }

    // ── Close button + ESC ────────────────────────────────────────────────────

    @FXML
    private void handleClose() {
        closeStage();
    }

    private void closeStage() {
        Stage stage = (Stage) categoryLabel.getScene().getWindow();
        if (stage != null) stage.close();
    }

    // ── Add Food ───────────────────────────────────────────────────────────────

    @FXML
    private void openAddFood() {
        try {
            if (currentCategory == null) {
                new Alert(Alert.AlertType.ERROR, "No category selected").show();
                return;
            }
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/com/example/orderingsystem/AddFood/AddFood.fxml"));
            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            Scene scene = new Scene(loader.load());

            // ESC closes the add-food dialog
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) stage.close();
            });

            stage.setScene(scene);
            stage.setTitle("Add Food Item");

            AddFoodController controller = loader.getController();
            controller.setParentController(this);
            controller.setCategory(currentCategory);

            stage.showAndWait();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to open Add Food").show();
        }
    }

    // ── Delete Food ────────────────────────────────────────────────────────────

    @FXML
    private void handleDeleteFood() {
        MenuItem selected = foodTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING,
                    "Please select a food item to delete.").show();
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Food");
        confirm.setHeaderText("Delete \"" + selected.getName() + "\"?");
        confirm.setContentText(
                "This will also delete all its ingredients. This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                FoodDAO.deleteFood(selected.getId());
                loadFoods();
            }
        });
    }

    // ── Recipe Costing ────────────────────────────────────────────────────────

    @FXML
    private void openFoodSettings() {
        MenuItem selected = foodTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING,
                    "Please select a food item first.").show();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource(
                            "/com/example/orderingsystem/AddFood/FoodSettings.fxml"));
            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            Scene scene = new Scene(loader.load());

            // ESC closes the recipe costing window
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) stage.close();
            });

            stage.setScene(scene);
            stage.setTitle("Recipe Costing — " + selected.getName());

            FoodSettingsController controller = loader.getController();
            controller.setFood(selected, this);

            stage.showAndWait();
            loadFoods();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR,
                    "Failed to open Food Settings: " + e.getMessage()).show();
        }
    }

    public void refreshTable() {
        loadFoods();
    }

    // ── Inline editable name cell ──────────────────────────────────────────────

    /**
     * Double-click a food name to rename it inline.
     * Enter or focus-loss commits; ESC cancels without closing the window.
     */
    private class EditableNameCell extends TableCell<MenuItem, String> {
        private final TextField textField = new TextField();

        EditableNameCell() {
            // Enter commits
            textField.setOnAction(e -> commitEdit(textField.getText().trim()));

            // ESC cancels edit but does NOT close the stage
            textField.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    e.consume(); // prevent scene-level ESC from firing
                    cancelEdit();
                }
            });

            // Clicking away commits
            textField.focusedProperty().addListener((obs, wasFocused, isFocused) -> {
                if (!isFocused && isEditing()) commitEdit(textField.getText().trim());
            });
        }

        @Override
        public void startEdit() {
            super.startEdit();
            textField.setText(getItem());
            setGraphic(textField);
            setText(null);
            textField.requestFocus();
            textField.selectAll();
        }

        @Override
        public void cancelEdit() {
            super.cancelEdit();
            setText(getItem());
            setGraphic(null);
        }

        @Override
        public void commitEdit(String newName) {
            if (newName == null || newName.isBlank()) {
                cancelEdit();
                return;
            }
            super.commitEdit(newName);
            MenuItem food = getTableView().getItems().get(getIndex());
            if (!newName.equals(food.getName())) {
                FoodDAO.renameFood(food.getId(), newName);
                loadFoods(); // reload from DB so all columns reflect the saved name
            }
        }

        @Override
        protected void updateItem(String item, boolean empty) {
            super.updateItem(item, empty);
            if (empty || item == null) {
                setText(null);
                setGraphic(null);
            } else if (isEditing()) {
                textField.setText(item);
                setGraphic(textField);
                setText(null);
            } else {
                setText(item);
                setGraphic(null);
            }
        }
    }
}