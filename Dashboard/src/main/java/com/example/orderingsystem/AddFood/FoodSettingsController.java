package com.example.orderingsystem.AddFood;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.util.converter.DoubleStringConverter;

import java.text.DecimalFormat;

public class FoodSettingsController {

    @FXML private Label foodNameLabel;

    @FXML private TextField ingredientNameField;
    @FXML private TextField ingredientQtyField;
    @FXML private TextField ingredientPriceField;

    @FXML private TableView<Ingredient>           ingredientTable;
    @FXML private TableColumn<Ingredient, String> ingNameCol;
    @FXML private TableColumn<Ingredient, String> ingQtyCol;
    @FXML private TableColumn<Ingredient, Double> ingPriceCol;

    @FXML private Label  ingredientCostLabel;
    @FXML private Label  foodCostPctLabel;
    @FXML private TextField sellingPriceField;

    private final ObservableList<Ingredient> ingredientList = FXCollections.observableArrayList();
    private MenuItem currentFood;
    private FoodPageController parentController;
    private static final DecimalFormat DF = new DecimalFormat("0.00");

    @FXML
    public void initialize() {
        ingNameCol.setCellValueFactory(new PropertyValueFactory<>("name"));
        ingQtyCol.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        ingPriceCol.setCellValueFactory(new PropertyValueFactory<>("price"));

        ingredientTable.setEditable(true);

        ingNameCol.setCellFactory(TextFieldTableCell.forTableColumn());
        ingNameCol.setOnEditCommit(e -> {
            e.getRowValue().setName(e.getNewValue());
            IngredientDAO.updateIngredient(
                    e.getRowValue().getId(),
                    e.getNewValue(),
                    e.getRowValue().getQuantity(),
                    e.getRowValue().getPrice()
            );
            recalculateCost();
        });

        ingQtyCol.setCellFactory(TextFieldTableCell.forTableColumn());
        ingQtyCol.setOnEditCommit(e -> {
            e.getRowValue().setQuantity(e.getNewValue());
            IngredientDAO.updateIngredient(
                    e.getRowValue().getId(),
                    e.getRowValue().getName(),
                    e.getNewValue(),
                    e.getRowValue().getPrice()
            );
        });

        ingPriceCol.setCellFactory(TextFieldTableCell.forTableColumn(new DoubleStringConverter()));
        ingPriceCol.setOnEditCommit(e -> {
            e.getRowValue().setPrice(e.getNewValue());
            IngredientDAO.updateIngredient(
                    e.getRowValue().getId(),
                    e.getRowValue().getName(),
                    e.getRowValue().getQuantity(),
                    e.getNewValue()
            );
            recalculateCost();
        });

        ingredientTable.setItems(ingredientList);
    }

    public void setFood(MenuItem food, FoodPageController parent) {
        this.currentFood      = food;
        this.parentController = parent;

        foodNameLabel.setText(food.getName());
        sellingPriceField.setText(DF.format(food.getSellingPrice()));

        loadIngredients();
    }

    private void loadIngredients() {
        ingredientList.clear();
        ingredientList.addAll(IngredientDAO.getIngredientsByFood(currentFood.getId()));
        recalculateCost();
    }

    private void recalculateCost() {
        double total = ingredientList.stream()
                .mapToDouble(Ingredient::getPrice)
                .sum();

        ingredientCostLabel.setText("PHP " + DF.format(total));

        FoodDAO.updateIngredientCost(currentFood.getId(), total);
        currentFood.setIngredientCost(total);

        try {
            double sp = Double.parseDouble(sellingPriceField.getText().trim());
            if (sp > 0) {
                double pct = (total / sp) * 100;
                foodCostPctLabel.setText(DF.format(pct) + "% food cost");
            } else {
                foodCostPctLabel.setText("--");
            }
        } catch (NumberFormatException ex) {
            foodCostPctLabel.setText("--");
        }
    }

    @FXML
    private void handleAddIngredient() {
        String name  = ingredientNameField.getText().trim();
        String qty   = ingredientQtyField.getText().trim();
        String prStr = ingredientPriceField.getText().trim();

        if (name.isEmpty() || prStr.isEmpty()) {
            new Alert(Alert.AlertType.WARNING, "Ingredient name and price are required.").show();
            return;
        }

        try {
            double price = Double.parseDouble(prStr);
            IngredientDAO.addIngredient(currentFood.getId(), name, qty.isEmpty() ? "-" : qty, price);
            loadIngredients();

            ingredientNameField.clear();
            ingredientQtyField.clear();
            ingredientPriceField.clear();
            ingredientNameField.requestFocus();

        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Invalid price value.").show();
        }
    }

    @FXML
    private void handleDeleteIngredient() {
        Ingredient selected = ingredientTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            new Alert(Alert.AlertType.WARNING, "Please select an ingredient to delete.").show();
            return;
        }
        IngredientDAO.deleteIngredient(selected.getId());
        loadIngredients();
    }

    @FXML
    private void handleSaveSellingPrice() {
        try {
            double sp = Double.parseDouble(sellingPriceField.getText().trim());
            FoodDAO.updateSellingPrice(currentFood.getId(), sp);
            currentFood.setSellingPrice(sp);
            recalculateCost();

            new Alert(Alert.AlertType.INFORMATION, "Selling price saved successfully!").show();
        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Invalid selling price.").show();
        }
    }
}
