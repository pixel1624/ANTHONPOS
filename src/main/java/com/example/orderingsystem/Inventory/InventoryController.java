package com.example.orderingsystem.Inventory;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class InventoryController {

    // ── FXML — shared ─────────────────────────────────────────────────────────
    @FXML private TabPane  tabPane;
    @FXML private Tab      tabIngredients;
    @FXML private Tab      tabPackaging;
    @FXML private TextField txtSearch;
    @FXML private Label     lblStatus;
    @FXML private Button    btnLowStock;
    @FXML private Button    btnAdd;

    // ── FXML — ingredients table ──────────────────────────────────────────────
    @FXML private TableView<Ingredient>           ingredientTable;
    @FXML private TableColumn<Ingredient, String> iColName;
    @FXML private TableColumn<Ingredient, Double> iColQuantity;
    @FXML private TableColumn<Ingredient, String> iColUnit;
    @FXML private TableColumn<Ingredient, Double> iColPrice;
    @FXML private TableColumn<Ingredient, Double> iColThreshold;
    @FXML private TableColumn<Ingredient, String> iColStatus;
    @FXML private TableColumn<Ingredient, Void>   iColActions;

    // ── FXML — packaging table ────────────────────────────────────────────────
    @FXML private TableView<Packaging>           packagingTable;
    @FXML private TableColumn<Packaging, String> pColName;
    @FXML private TableColumn<Packaging, Double> pColQuantity;
    @FXML private TableColumn<Packaging, String> pColUnit;
    @FXML private TableColumn<Packaging, Double> pColPrice;
    @FXML private TableColumn<Packaging, Double> pColThreshold;
    @FXML private TableColumn<Packaging, String> pColStatus;
    @FXML private TableColumn<Packaging, Void>   pColActions;

    // ── State ─────────────────────────────────────────────────────────────────
    private final InventoryDAO  ingredientDao = new InventoryDAO();
    private final PackagingDAO  packagingDao  = new PackagingDAO();

    private final ObservableList<Ingredient> ingredientMaster = FXCollections.observableArrayList();
    private final ObservableList<Packaging>  packagingMaster  = FXCollections.observableArrayList();

    private FilteredList<Ingredient> filteredIngredients;
    private FilteredList<Packaging>  filteredPackaging;

    // ── Init ──────────────────────────────────────────────────────────────────
    @FXML
    public void initialize() {
        setupIngredientColumns();
        setupPackagingColumns();

        filteredIngredients = new FilteredList<>(ingredientMaster, p -> true);
        filteredPackaging   = new FilteredList<>(packagingMaster,  p -> true);

        ingredientTable.setItems(filteredIngredients);
        packagingTable.setItems(filteredPackaging);

        // Update header button label and status when tab changes
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            txtSearch.clear();
            clearFilter();
            if (newTab == tabPackaging) {
                btnAdd.setText("＋ Add Packaging");
                refreshPackagingStatus();
            } else {
                btnAdd.setText("＋ Add Ingredient");
                refreshIngredientStatus();
            }
        });

        loadAll();
    }

    // ── Load all data ─────────────────────────────────────────────────────────
    @FXML
    public void loadAll() {
        loadIngredients();
        loadPackaging();
    }

    private void loadIngredients() {
        try {
            List<Ingredient> items = ingredientDao.getAllIngredients();
            ingredientMaster.setAll(items);
            refreshIngredientStatus();
        } catch (SQLException e) {
            showError("Failed to load ingredients", e.getMessage());
        }
    }

    private void loadPackaging() {
        try {
            List<Packaging> items = packagingDao.getAllPackaging();
            packagingMaster.setAll(items);
            refreshPackagingStatus();
        } catch (SQLException e) {
            showError("Failed to load packaging", e.getMessage());
        }
    }

    // ── Status bar helpers ────────────────────────────────────────────────────
    private void refreshIngredientStatus() {
        long low = ingredientMaster.stream().filter(Ingredient::isLowStock).count();
        lblStatus.setText("Ingredients: " + ingredientMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateLowStockButton();
    }

    private void refreshPackagingStatus() {
        long low = packagingMaster.stream().filter(Packaging::isLowStock).count();
        lblStatus.setText("Packaging items: " + packagingMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateLowStockButton();
    }

    private void updateLowStockButton() {
        long totalLow = ingredientMaster.stream().filter(Ingredient::isLowStock).count()
                      + packagingMaster.stream().filter(Packaging::isLowStock).count();
        if (totalLow > 0) {
            btnLowStock.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; " +
                                 "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        } else {
            btnLowStock.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151; " +
                                 "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        }
    }

    // ── Search / filter ───────────────────────────────────────────────────────
    @FXML
    private void filterTable() {
        String query = txtSearch.getText().toLowerCase().trim();
        filteredIngredients.setPredicate(ing ->
                query.isEmpty() || ing.getName().toLowerCase().contains(query));
        filteredPackaging.setPredicate(pkg ->
                query.isEmpty() || pkg.getName().toLowerCase().contains(query));
    }

    private void clearFilter() {
        filteredIngredients.setPredicate(p -> true);
        filteredPackaging.setPredicate(p -> true);
    }

    // ── Add dialog — routes by active tab ────────────────────────────────────
    @FXML
    private void openAddDialog() {
        if (tabPane.getSelectionModel().getSelectedItem() == tabPackaging) {
            openAddPackagingDialog();
        } else {
            openAddIngredientDialog();
        }
    }

    // ── Ingredient CRUD ───────────────────────────────────────────────────────
    private void openAddIngredientDialog() {
        Dialog<Ingredient> dialog = buildIngredientDialog(null);
        dialog.setTitle("Add New Ingredient");
        dialog.showAndWait().ifPresent(ing -> {
            try { ingredientDao.addIngredient(ing); loadIngredients(); }
            catch (SQLException e) { showError("Failed to add ingredient", e.getMessage()); }
        });
    }

    private void openEditIngredientDialog(Ingredient existing) {
        Dialog<Ingredient> dialog = buildIngredientDialog(existing);
        dialog.setTitle("Edit Ingredient");
        dialog.showAndWait().ifPresent(updated -> {
            try { ingredientDao.updateIngredient(updated); loadIngredients(); }
            catch (SQLException e) { showError("Failed to update ingredient", e.getMessage()); }
        });
    }

    private void confirmDeleteIngredient(Ingredient ing) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Ingredient");
        confirm.setHeaderText("Delete \"" + ing.getName() + "\"?");
        confirm.setContentText("This will also remove it from any linked menu items. This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try { ingredientDao.deleteIngredient(ing.getId()); loadIngredients(); }
                catch (SQLException e) { showError("Failed to delete ingredient", e.getMessage()); }
            }
        });
    }

    // ── Packaging CRUD ────────────────────────────────────────────────────────
    private void openAddPackagingDialog() {
        Dialog<Packaging> dialog = buildPackagingDialog(null);
        dialog.setTitle("Add Packaging / Utensil");
        dialog.showAndWait().ifPresent(pkg -> {
            try { packagingDao.addPackaging(pkg); loadPackaging(); }
            catch (SQLException e) { showError("Failed to add packaging", e.getMessage()); }
        });
    }

    private void openEditPackagingDialog(Packaging existing) {
        Dialog<Packaging> dialog = buildPackagingDialog(existing);
        dialog.setTitle("Edit Packaging / Utensil");
        dialog.showAndWait().ifPresent(updated -> {
            try { packagingDao.updatePackaging(updated); loadPackaging(); }
            catch (SQLException e) { showError("Failed to update packaging", e.getMessage()); }
        });
    }

    private void confirmDeletePackaging(Packaging pkg) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Packaging");
        confirm.setHeaderText("Delete \"" + pkg.getName() + "\"?");
        confirm.setContentText("This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try { packagingDao.deletePackaging(pkg.getId()); loadPackaging(); }
                catch (SQLException e) { showError("Failed to delete packaging", e.getMessage()); }
            }
        });
    }

    // ── Low stock alert ───────────────────────────────────────────────────────
    @FXML
    private void showLowStockAlert() {
        try {
            List<Ingredient> lowIng = ingredientDao.getLowStockIngredients();
            List<Packaging>  lowPkg = packagingDao.getLowStockPackaging();

            if (lowIng.isEmpty() && lowPkg.isEmpty()) {
                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setTitle("Stock Status");
                info.setHeaderText("All items are sufficiently stocked.");
                info.show();
                return;
            }

            StringBuilder sb = new StringBuilder();

            if (!lowIng.isEmpty()) {
                sb.append("── Ingredients ──\n");
                for (Ingredient ing : lowIng) {
                    sb.append(String.format("• %s — %.2f %s (threshold: %.2f %s)%n",
                            ing.getName(), ing.getQuantity(), ing.getUnit(),
                            ing.getLowStockThreshold(), ing.getUnit()));
                }
            }
            if (!lowPkg.isEmpty()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("── Packaging & Utensils ──\n");
                for (Packaging pkg : lowPkg) {
                    sb.append(String.format("• %s — %.2f %s (threshold: %.2f %s)%n",
                            pkg.getName(), pkg.getQuantity(), pkg.getUnit(),
                            pkg.getLowStockThreshold(), pkg.getUnit()));
                }
            }

            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Low Stock Warning");
            alert.setHeaderText((lowIng.size() + lowPkg.size()) + " item(s) are running low:");
            alert.setContentText(sb.toString());
            alert.getDialogPane().setMinWidth(480);
            alert.show();

        } catch (SQLException e) {
            showError("Failed to fetch low stock items", e.getMessage());
        }
    }

    // ── Column setup — ingredients ────────────────────────────────────────────
    private void setupIngredientColumns() {
        iColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        iColQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        iColUnit.setCellValueFactory(new PropertyValueFactory<>("unit"));
        iColPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        iColThreshold.setCellValueFactory(new PropertyValueFactory<>("lowStockThreshold"));

        iColPrice.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });
        iColQuantity.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });
        iColStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Ingredient ing = getTableView().getItems().get(getIndex());
                if (ing.isLowStock()) { setText("⚠ LOW"); setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                else                  { setText("✓ OK");  setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
            }
        });
        iColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = new Button("Edit");
            private final Button btnDelete = new Button("Delete");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnEdit.setOnAction(e   -> openEditIngredientDialog(getTableView().getItems().get(getIndex())));
                btnDelete.setOnAction(e -> confirmDeleteIngredient(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    // ── Column setup — packaging ──────────────────────────────────────────────
    private void setupPackagingColumns() {
        pColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        pColQuantity.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        pColUnit.setCellValueFactory(new PropertyValueFactory<>("unit"));
        pColPrice.setCellValueFactory(new PropertyValueFactory<>("price"));
        pColThreshold.setCellValueFactory(new PropertyValueFactory<>("lowStockThreshold"));

        pColPrice.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });
        pColQuantity.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("%.2f", val));
            }
        });
        pColStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Packaging pkg = getTableView().getItems().get(getIndex());
                if (pkg.isLowStock()) { setText("⚠ LOW"); setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                else                  { setText("✓ OK");  setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
            }
        });
        pColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = new Button("Edit");
            private final Button btnDelete = new Button("Delete");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnEdit.setOnAction(e   -> openEditPackagingDialog(getTableView().getItems().get(getIndex())));
                btnDelete.setOnAction(e -> confirmDeletePackaging(getTableView().getItems().get(getIndex())));
            }
            @Override protected void updateItem(Void val, boolean empty) {
                super.updateItem(val, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    // ── Dialog builders ───────────────────────────────────────────────────────
    private Dialog<Ingredient> buildIngredientDialog(Ingredient existing) {
        Dialog<Ingredient> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField        tfName      = new TextField();
        TextField        tfQuantity  = new TextField();
        ComboBox<String> cbUnit      = new ComboBox<>(FXCollections.observableArrayList("g", "ml", "kg", "L", "pcs"));
        TextField        tfPrice     = new TextField();
        TextField        tfThreshold = new TextField();
        cbUnit.setPromptText("Select unit");

        if (existing != null) {
            tfName.setText(existing.getName());
            tfQuantity.setText(String.valueOf(existing.getQuantity()));
            cbUnit.setValue(existing.getUnit());
            tfPrice.setText(String.valueOf(existing.getPrice()));
            tfThreshold.setText(String.valueOf(existing.getLowStockThreshold()));
        }

        GridPane grid = buildFormGrid();
        grid.add(new Label("Ingredient Name:"),    0, 0); grid.add(tfName,      1, 0);
        grid.add(new Label("Quantity:"),           0, 1); grid.add(tfQuantity,  1, 1);
        grid.add(new Label("Unit:"),               0, 2); grid.add(cbUnit,      1, 2);
        grid.add(new Label("Price (₱):"),          0, 3); grid.add(tfPrice,     1, 3);
        grid.add(new Label("Low Stock Alert At:"), 0, 4); grid.add(tfThreshold, 1, 4);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank() || tfQuantity.getText().isBlank() ||
                cbUnit.getValue() == null  || tfPrice.getText().isBlank() || tfThreshold.getText().isBlank());
        tfName.textProperty().addListener((o, a, b) -> validate.run());
        tfQuantity.textProperty().addListener((o, a, b) -> validate.run());
        cbUnit.valueProperty().addListener((o, a, b) -> validate.run());
        tfPrice.textProperty().addListener((o, a, b) -> validate.run());
        tfThreshold.textProperty().addListener((o, a, b) -> validate.run());

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                return new Ingredient(
                        existing != null ? existing.getId() : 0,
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

    private Dialog<Packaging> buildPackagingDialog(Packaging existing) {
        Dialog<Packaging> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField        tfName      = new TextField();
        TextField        tfQuantity  = new TextField();
        ComboBox<String> cbUnit      = new ComboBox<>(FXCollections.observableArrayList(
                "pcs", "boxes", "rolls", "packs", "sets", "bags"));
        TextField        tfPrice     = new TextField();
        TextField        tfThreshold = new TextField();
        cbUnit.setPromptText("Select unit");

        if (existing != null) {
            tfName.setText(existing.getName());
            tfQuantity.setText(String.valueOf(existing.getQuantity()));
            cbUnit.setValue(existing.getUnit());
            tfPrice.setText(String.valueOf(existing.getPrice()));
            tfThreshold.setText(String.valueOf(existing.getLowStockThreshold()));
        }

        GridPane grid = buildFormGrid();
        grid.add(new Label("Packaging / Utensil:"),  0, 0); grid.add(tfName,      1, 0);
        grid.add(new Label("Quantity:"),             0, 1); grid.add(tfQuantity,  1, 1);
        grid.add(new Label("Unit:"),                 0, 2); grid.add(cbUnit,      1, 2);
        grid.add(new Label("Unit Cost (₱):"),        0, 3); grid.add(tfPrice,     1, 3);
        grid.add(new Label("Low Stock Alert At:"),   0, 4); grid.add(tfThreshold, 1, 4);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank() || tfQuantity.getText().isBlank() ||
                cbUnit.getValue() == null  || tfPrice.getText().isBlank() || tfThreshold.getText().isBlank());
        tfName.textProperty().addListener((o, a, b) -> validate.run());
        tfQuantity.textProperty().addListener((o, a, b) -> validate.run());
        cbUnit.valueProperty().addListener((o, a, b) -> validate.run());
        tfPrice.textProperty().addListener((o, a, b) -> validate.run());
        tfThreshold.textProperty().addListener((o, a, b) -> validate.run());

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                return new Packaging(
                        existing != null ? existing.getId() : 0,
                        tfName.getText().trim(),
                        Double.parseDouble(tfQuantity.getText().trim()),
                        cbUnit.getValue(),
                        Double.parseDouble(tfPrice.getText().trim()),
                        Double.parseDouble(tfThreshold.getText().trim())
                );
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Unit Cost, and Low Stock values must be numbers.");
                return null;
            }
        });
        return dialog;
    }

    // ── Shared helpers ────────────────────────────────────────────────────────
    private GridPane buildFormGrid() {
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(20));
        return grid;
    }

    private void showError(String header, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Error");
        alert.setHeaderText(header);
        alert.setContentText(content);
        alert.show();
    }

    // ── Public API — called by order module ───────────────────────────────────
    /** Deducts ingredient stock when an order is placed. */
    public void triggerIngredientDeduction(String menuItemName, int quantity) {
        try { ingredientDao.deductStockForMenuItem(menuItemName, quantity); loadIngredients(); }
        catch (SQLException e) { showError("Ingredient deduction failed", e.getMessage()); }
    }

    /** Deducts packaging stock when an order is placed. */
    public void triggerPackagingDeduction(String menuItemName, int quantity) {
        try { packagingDao.deductStockForMenuItem(menuItemName, quantity); loadPackaging(); }
        catch (SQLException e) { showError("Packaging deduction failed", e.getMessage()); }
    }

    /**
     * Legacy alias — kept so existing OrderController calls don't break.
     * Routes to ingredient deduction.
     */
    public void triggerDeduction(String menuItemName, int quantity) {
        triggerIngredientDeduction(menuItemName, quantity);
    }
}
