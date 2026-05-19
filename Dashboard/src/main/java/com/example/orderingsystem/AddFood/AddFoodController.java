package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.MenuManagement.Category;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.stage.Stage;

public class AddFoodController {

    @FXML private TextField nameField;
    @FXML private TextField sellingPriceField;

    private FoodPageController parentController;
    private Category category;

    public void setParentController(FoodPageController controller) {
        this.parentController = controller;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    @FXML
    private void handleSave() {
        if (category == null) {
            new Alert(Alert.AlertType.ERROR, "No category selected").show();
            return;
        }

        String name            = nameField.getText().trim();
        String sellingPriceText = sellingPriceField.getText().trim();

        if (name.isEmpty() || sellingPriceText.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Please fill in all fields.").show();
            return;
        }

        try {
            double sellingPrice = Double.parseDouble(sellingPriceText);

            FoodDAO.addFood(name, sellingPrice, category.getId());

            parentController.refreshTable();

            Stage stage = (Stage) nameField.getScene().getWindow();
            stage.close();

        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Invalid price value.").show();
        }
    }

    @FXML
    private void handleCancel() {
        Stage stage = (Stage) nameField.getScene().getWindow();
        stage.close();
    }
}
