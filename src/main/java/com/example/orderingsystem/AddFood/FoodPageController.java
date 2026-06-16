package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.MenuManagement.Category;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class FoodPageController {

    @FXML private Label     categoryLabel;
    @FXML private TableView<MenuItem> foodTable;
    @FXML private TableColumn<MenuItem, String> nameCol;
    @FXML private TableColumn<MenuItem, Double> ingredientCostCol;
    @FXML private TableColumn<MenuItem, Double> sellingPriceCol;

    private final ObservableList<MenuItem> foodList = FXCollections.observableArrayList();
    private Category currentCategory;

    @FXML
    public void initialize() {
        nameCol.setCellValueFactory(new PropertyValueFactory<>("name"));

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
            }
        });

        foodTable.setItems(foodList);
    }

    public void setCategory(Category category) {
        this.currentCategory = category;
        categoryLabel.setText(category.getName());
        loadFoods();
    }

    private void loadFoods() {
        if (currentCategory == null) return;
        foodList.clear();
        foodList.addAll(FoodDAO.getFoodsByCategory(currentCategory.getId()));
    }

    @FXML
    private void openAddFood() {
        try {
            if (currentCategory == null) {
                new Alert(Alert.AlertType.ERROR, "No category selected").show();
                return;
            }
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/AddFood.fxml")
            );
            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(loader.load()));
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

    @FXML
    private void handleDeleteFood() {
        MenuItem selected = foodTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING, "Please select a food item to delete.").show();
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Food");
        confirm.setHeaderText("Delete \"" + selected.getName() + "\"?");
        confirm.setContentText("This will also delete all its ingredients. This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                FoodDAO.deleteFood(selected.getId());
                loadFoods();
            }
        });
    }

    @FXML
    private void openFoodSettings() {
        MenuItem selected = foodTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING, "Please select a food item first.").show();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/FoodSettings.fxml")
            );
            Stage stage = new Stage();
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setScene(new Scene(loader.load()));
            stage.setTitle("Recipe Costing — " + selected.getName());

            FoodSettingsController controller = loader.getController();
            controller.setFood(selected, this);

            stage.showAndWait();
            loadFoods();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to open Food Settings: " + e.getMessage()).show();
        }
    }

    public void refreshTable() {
        loadFoods();
    }
}