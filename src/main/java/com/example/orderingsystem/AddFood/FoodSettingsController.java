package com.example.orderingsystem.AddFood;

import com.example.orderingsystem.Database.DatabaseConnection;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.util.converter.DoubleStringConverter;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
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

    @FXML private Label     ingredientCostLabel;
    @FXML private Label     foodCostPctLabel;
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

            // 1. Add to food_ingredients (recipe costing) as before
            IngredientDAO.addIngredient(currentFood.getId(), name, qty.isEmpty() ? "-" : qty, price);

            // 2. Auto-add to inventory at ZERO quantity if not yet existing,
            //    then link to menu_ingredients for stock deduction on orders
            int inventoryId = ensureInventoryEntry(name, parseUnit(qty), price);
            if (inventoryId != -1) {
                // qty field here is the per-serving amount required (for deduction)
                double qtyRequired = parseNumeric(qty);
                ensureMenuIngredientLink(currentFood.getId(), currentFood.getName(), inventoryId, qtyRequired);
            }

            loadIngredients();
            ingredientNameField.clear();
            ingredientQtyField.clear();
            ingredientPriceField.clear();
            ingredientNameField.requestFocus();

        } catch (NumberFormatException e) {
            new Alert(Alert.AlertType.ERROR, "Invalid price value.").show();
        }
    }

    /**
     * Checks if an inventory row with this ingredient name exists (case-insensitive).
     * If NOT, inserts a new row with quantity = 0 (no stock assumed yet).
     * Returns the inventory row id either way.
     */
    private int ensureInventoryEntry(String name, String unit, double price) {
        String checkSql  = "SELECT id FROM inventory WHERE LOWER(ingredient_name) = LOWER(?)";
        String insertSql =
            "INSERT INTO inventory (ingredient_name, quantity, unit, price, low_stock_threshold) " +
            "VALUES (?, 0, ?, ?, 0) RETURNING id";  // quantity starts at 0, threshold at 0

        try (Connection conn = DatabaseConnection.getConnection()) {

            // Already exists? Return its id
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setString(1, name);
                ResultSet rs = check.executeQuery();
                if (rs.next()) return rs.getInt("id");
            }

            // Doesn't exist — insert with quantity = 0
            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setString(1, name);
                insert.setString(2, unit.isEmpty() ? "pcs" : unit);
                insert.setDouble(3, price);
                ResultSet rs = insert.executeQuery();
                if (rs.next()) return rs.getInt("id");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    /**
     * Creates a menu_ingredients row linking food_id (int) → inventory_id (int),
     * only if that exact link doesn't already exist.
     *
     * Uses integer food_id so OrderDAO can join without text matching —
     * spelling differences can never cause silent failures.
     */
    private void ensureMenuIngredientLink(int foodId, String foodName, int inventoryId, double quantityRequired) {
        String checkSql =
            "SELECT id FROM menu_ingredients WHERE food_id = ? AND inventory_id = ?";
        String insertSql =
            "INSERT INTO menu_ingredients (food_id, menu_item_name, inventory_id, quantity_required) " +
            "VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {

            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setInt(1, foodId);
                check.setInt(2, inventoryId);
                ResultSet rs = check.executeQuery();
                if (rs.next()) return; // link already exists
            }

            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setInt(1, foodId);
                insert.setString(2, foodName);
                insert.setInt(3, inventoryId);
                insert.setDouble(4, quantityRequired);
                insert.executeUpdate();
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** Extracts leading number from strings like "200g", "1.5 kg", "3". Returns 0 if none. */
    private static double parseNumeric(String raw) {
        if (raw == null || raw.isBlank() || raw.equals("-")) return 0;
        try {
            return Double.parseDouble(raw.trim().replaceAll("(?i)^([\\d.]+).*", "$1"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Extracts unit suffix like "g", "kg", "ml". Returns "pcs" as default. */
    private static String parseUnit(String raw) {
        if (raw == null || raw.isBlank() || raw.equals("-")) return "pcs";
        String unit = raw.trim().replaceAll("^[\\d.\\s]+", "").trim();
        return unit.isEmpty() ? "pcs" : unit;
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
