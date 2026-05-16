package com.example.orderingsystem.Inventory;  // ← changed

import com.example.orderingsystem.Inventory.InventoryDAO;   // ← changed
import com.example.orderingsystem.Inventory.Ingredient;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.util.StringConverter;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class InventoryController {

    // ── FXML fields ──────────────────────────────────────────────────────────
    @FXML private TableView<Ingredient> inventoryTable;
    @FXML private TableColumn<Ingredient, String>  colName;
    @FXML private TableColumn<Ingredient, Double>  colQuantity;
    @FXML private TableColumn<Ingredient, String>  colUnit;
    @FXML private TableColumn<Ingredient, Double>  colPrice;
    @FXML private TableColumn<Ingredient, Double>  colThreshold;
    @FXML private TableColumn<Ingredient, String>  colStatus;
    @FXML private TableColumn<Ingredient, Void>    colActions;
    @FXML private TextField txtSearch;
    @FXML private Label     lblStatus;
    @FXML private Button    btnLowStock;

    // ── State ─────────────────────────────────────────────────────────────────
    private final InventoryDAO dao = new InventoryDAO();
    private final ObservableList<Ingredient> masterList = FXCollections.observableArrayList();
    private FilteredList<Ingredient> filteredList;

    // ── Init ──────────────────────────────────────────────────────────────────
    @FXML
    public void initialize() {
        setupColumns();
        filteredList = new FilteredList<>(masterList, p -> true);
        inventoryTable.setItems(filteredList);
        loadInventory();
    }

    private void setupColumns() {
        colName.setCellValueFactory(new PropertyValueFactory<>("name"));
        colQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        colUnit.setCellValueFactory(new PropertyValueFactory<>("unit"));
        colPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        colThreshold.setCellValueFactory(new PropertyValueFactory<>("lowStockThreshold"));

        // Format price column with ₱ symbol
        colPrice.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });

        // Format quantity with 2 decimal places
        colQuantity.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });

        // Status column — shows LOW STOCK or OK
        colStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                if (ing.isLowStock()) {
                    setText("⚠ LOW");
                    setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;");
                } else {
                    setText("✓ OK");
                    setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;");
                }
            }
        });

        // Actions column — Edit and Delete buttons
        colActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = new Button("Edit");
            private final Button btnDelete = new Button("Delete");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);

            {
                btnEdit.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");

                btnEdit.setOnAction(e -> {
                    Ingredient ing = getTableView().getItems().get(getIndex());
                    openEditDialog(ing);
                });
                btnDelete.setOnAction(e -> {
                    Ingredient ing = getTableView().getItems().get(getIndex());
                    confirmAndDelete(ing);
                });
            }

            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    // ── Load data ─────────────────────────────────────────────────────────────
    @FXML
    public void loadInventory() {
        try {
            List<Ingredient> items = dao.getAllIngredients();
            masterList.setAll(items);

            long lowCount = items.stream().filter(Ingredient::isLowStock).count();
            lblStatus.setText("Total ingredients: " + items.size() +
                    (lowCount > 0 ? "   |   ⚠ " + lowCount + " low stock item(s)" : ""));

            if (lowCount > 0) {
                btnLowStock.setStyle("-fx-background-color: #e53935; -fx-text-fill: white;");
            } else {
                btnLowStock.setStyle("");
            }

        } catch (SQLException e) {
            showError("Failed to load inventory", e.getMessage());
        }
    }

    // ── Search / filter ───────────────────────────────────────────────────────
    @FXML
    private void filterTable() {
        String query = txtSearch.getText().toLowerCase().trim();
        filteredList.setPredicate(ing ->
                query.isEmpty() || ing.getName().toLowerCase().contains(query)
        );
    }

    // ── Add dialog ────────────────────────────────────────────────────────────
    @FXML
    private void openAddDialog() {
        Dialog<Ingredient> dialog = buildIngredientDialog(null);
        dialog.setTitle("Add New Ingredient");
        Optional<Ingredient> result = dialog.showAndWait();
        result.ifPresent(ing -> {
            try {
                dao.addIngredient(ing);
                loadInventory();
            } catch (SQLException e) {
                showError("Failed to add ingredient", e.getMessage());
            }
        });
    }

    // ── Edit dialog ───────────────────────────────────────────────────────────
    private void openEditDialog(Ingredient existing) {
        Dialog<Ingredient> dialog = buildIngredientDialog(existing);
        dialog.setTitle("Edit Ingredient");
        Optional<Ingredient> result = dialog.showAndWait();
        result.ifPresent(updated -> {
            try {
                dao.updateIngredient(updated);
                loadInventory();
            } catch (SQLException e) {
                showError("Failed to update ingredient", e.getMessage());
            }
        });
    }

    // ── Delete confirm ────────────────────────────────────────────────────────
    private void confirmAndDelete(Ingredient ing) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Ingredient");
        confirm.setHeaderText("Delete " + ing.getName() + "?");
        confirm.setContentText("This will also remove it from any linked menu items. This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try {
                    dao.deleteIngredient(ing.getId());
                    loadInventory();
                } catch (SQLException e) {
                    showError("Failed to delete ingredient", e.getMessage());
                }
            }
        });
    }

    // ── Low stock alert ───────────────────────────────────────────────────────
    @FXML
    private void showLowStockAlert() {
        try {
            List<Ingredient> lowItems = dao.getLowStockIngredients();
            if (lowItems.isEmpty()) {
                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setTitle("Stock Status");
                info.setHeaderText("All ingredients are sufficiently stocked.");
                info.show();
                return;
            }

            StringBuilder sb = new StringBuilder();
            for (Ingredient ing : lowItems) {
                sb.append(String.format("• %s — %.2f %s (threshold: %.2f %s)%n",
                        ing.getName(), ing.getQuantity(), ing.getUnit(),
                        ing.getLowStockThreshold(), ing.getUnit()));
            }

            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Low Stock Warning");
            alert.setHeaderText(lowItems.size() + " ingredient(s) are running low:");
            alert.setContentText(sb.toString());
            alert.getDialogPane().setMinWidth(450);
            alert.show();

        } catch (SQLException e) {
            showError("Failed to fetch low stock items", e.getMessage());
        }
    }

    // ── Reusable Add/Edit dialog builder ─────────────────────────────────────
    private Dialog<Ingredient> buildIngredientDialog(Ingredient existing) {
        Dialog<Ingredient> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        // Form fields
        TextField    tfName      = new TextField();
        TextField    tfQuantity  = new TextField();
        ComboBox<String> cbUnit  = new ComboBox<>(FXCollections.observableArrayList("g", "ml"));
        TextField    tfPrice     = new TextField();
        TextField    tfThreshold = new TextField();

        cbUnit.setPromptText("Select unit");

        // Pre-fill if editing
        if (existing != null) {
            tfName.setText(existing.getName());
            tfQuantity.setText(String.valueOf(existing.getQuantity()));
            cbUnit.setValue(existing.getUnit());
            tfPrice.setText(String.valueOf(existing.getPrice()));
            tfThreshold.setText(String.valueOf(existing.getLowStockThreshold()));
        }

        // Layout
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));

        grid.add(new Label("Ingredient Name:"), 0, 0); grid.add(tfName, 1, 0);
        grid.add(new Label("Quantity:"),        0, 1); grid.add(tfQuantity, 1, 1);
        grid.add(new Label("Unit:"),            0, 2); grid.add(cbUnit, 1, 2);
        grid.add(new Label("Price (₱):"),       0, 3); grid.add(tfPrice, 1, 3);
        grid.add(new Label("Low Stock Alert At:"), 0, 4); grid.add(tfThreshold, 1, 4);

        dialog.getDialogPane().setContent(grid);

        // Disable OK button until required fields are filled
        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);

        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank() ||
                        tfQuantity.getText().isBlank() ||
                        cbUnit.getValue() == null ||
                        tfPrice.getText().isBlank() ||
                        tfThreshold.getText().isBlank()
        );

        tfName.textProperty().addListener((o, a, b) -> validate.run());
        tfQuantity.textProperty().addListener((o, a, b) -> validate.run());
        cbUnit.valueProperty().addListener((o, a, b) -> validate.run());
        tfPrice.textProperty().addListener((o, a, b) -> validate.run());
        tfThreshold.textProperty().addListener((o, a, b) -> validate.run());

        // Result converter
        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                int id = (existing != null) ? existing.getId() : 0;
                return new Ingredient(
                        id,
                        tfName.getText().trim(),
                        Double.parseDouble(tfQuantity.getText().trim()),
                        cbUnit.getValue(),
                        Double.parseDouble(tfPrice.getText().trim()),
                        Double.parseDouble(tfThreshold.getText().trim())
                );
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Price, and Low Stock values must be numbers.");
                return null;
            }
        });

        return dialog;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────
    private void showError(String header, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.show();
    }

    /**
     * Public method — called by POS module to trigger automatic stock deduction.
     * Example: InventoryController.triggerDeduction("Burger", 2);
     */
    public void triggerDeduction(String menuItemName, int quantity) {
        try {
            dao.deductStockForMenuItem(menuItemName, quantity);
            loadInventory();
        } catch (SQLException e) {
            showError("Stock deduction failed", e.getMessage());
        }
    }
}
