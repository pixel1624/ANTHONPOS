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
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

public class InventoryController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");

    // ── FXML — shared ─────────────────────────────────────────────────────────
    @FXML private TabPane   tabPane;
    @FXML private Tab       tabIngredients;
    @FXML private Tab       tabPackaging;
    @FXML private Tab       tabCookware;
    @FXML private TextField txtSearch;
    @FXML private Label     lblStatus;
    @FXML private Button    btnLowStock;
    @FXML private Button    btnAdd;
    @FXML private Button    btnDepreciationAlert;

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

    // ── FXML — cookware table ─────────────────────────────────────────────────
    @FXML private TableView<Cookware>                    cookwareTable;
    @FXML private TableColumn<Cookware, String>          cColName;
    @FXML private TableColumn<Cookware, Integer>         cColQty;
    @FXML private TableColumn<Cookware, String>          cColBatchNo;
    @FXML private TableColumn<Cookware, LocalDate>       cColDateBought;
    @FXML private TableColumn<Cookware, Integer>         cColDeprMonths;
    @FXML private TableColumn<Cookware, LocalDate>       cColDeprDate;
    @FXML private TableColumn<Cookware, Double>          cColCost;
    @FXML private TableColumn<Cookware, Double>          cColValue;
    @FXML private TableColumn<Cookware, String>          cColCondition;
    @FXML private TableColumn<Cookware, String>          cColDeprStatus;
    @FXML private TableColumn<Cookware, Void>            cColActions;

    // ── State ─────────────────────────────────────────────────────────────────
    private final InventoryDAO ingredientDao = new InventoryDAO();
    private final PackagingDAO packagingDao  = new PackagingDAO();
    private final CookwareDAO  cookwareDao   = new CookwareDAO();

    private final ObservableList<Ingredient> ingredientMaster = FXCollections.observableArrayList();
    private final ObservableList<Packaging>  packagingMaster  = FXCollections.observableArrayList();
    private final ObservableList<Cookware>   cookwareMaster   = FXCollections.observableArrayList();

    private FilteredList<Ingredient> filteredIngredients;
    private FilteredList<Packaging>  filteredPackaging;
    private FilteredList<Cookware>   filteredCookware;

    // ── Init ──────────────────────────────────────────────────────────────────
    @FXML
    public void initialize() {
        setupIngredientColumns();
        setupPackagingColumns();
        setupCookwareColumns();

        filteredIngredients = new FilteredList<>(ingredientMaster, p -> true);
        filteredPackaging   = new FilteredList<>(packagingMaster,  p -> true);
        filteredCookware    = new FilteredList<>(cookwareMaster,   p -> true);

        ingredientTable.setItems(filteredIngredients);
        packagingTable.setItems(filteredPackaging);
        cookwareTable.setItems(filteredCookware);

        // Update header button labels/status when tab changes
        tabPane.getSelectionModel().selectedItemProperty().addListener((obs, oldTab, newTab) -> {
            txtSearch.clear();
            clearFilter();
            if (newTab == tabPackaging) {
                btnAdd.setText("＋ Add Packaging");
                refreshPackagingStatus();
            } else if (newTab == tabCookware) {
                btnAdd.setText("＋ Add Cookware");
                refreshCookwareStatus();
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
        loadCookware();
    }

    private void loadIngredients() {
        try {
            ingredientMaster.setAll(ingredientDao.getAllIngredients());
            refreshIngredientStatus();
        } catch (SQLException e) {
            showError("Failed to load ingredients", e.getMessage());
        }
    }

    private void loadPackaging() {
        try {
            packagingMaster.setAll(packagingDao.getAllPackaging());
            refreshPackagingStatus();
        } catch (SQLException e) {
            showError("Failed to load packaging", e.getMessage());
        }
    }

    private void loadCookware() {
        try {
            cookwareMaster.setAll(cookwareDao.getAllCookware());
            refreshCookwareStatus();
        } catch (SQLException e) {
            showError("Failed to load cookware", e.getMessage());
        }
    }

    // ── Status bar helpers ────────────────────────────────────────────────────
    private void refreshIngredientStatus() {
        long low = ingredientMaster.stream().filter(Ingredient::isLowStock).count();
        lblStatus.setText("Ingredients: " + ingredientMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateAlertButtons();
    }

    private void refreshPackagingStatus() {
        long low = packagingMaster.stream().filter(Packaging::isLowStock).count();
        lblStatus.setText("Packaging items: " + packagingMaster.size() +
                (low > 0 ? "   |   ⚠ " + low + " low stock" : ""));
        updateAlertButtons();
    }

    private void refreshCookwareStatus() {
        long overdue  = cookwareMaster.stream().filter(c -> "OVERDUE".equals(c.getDepreciationStatus())).count();
        long dueSoon  = cookwareMaster.stream().filter(c -> "DUE SOON".equals(c.getDepreciationStatus())).count();
        String extra  = "";
        if (overdue > 0)       extra = "   |   🔴 " + overdue + " overdue";
        else if (dueSoon > 0)  extra = "   |   🟡 " + dueSoon + " due soon";
        lblStatus.setText("Cookware items: " + cookwareMaster.size() + extra);
        updateAlertButtons();
    }

    private void updateAlertButtons() {
        // Low stock button
        long totalLow = ingredientMaster.stream().filter(Ingredient::isLowStock).count()
                      + packagingMaster.stream().filter(Packaging::isLowStock).count();
        if (totalLow > 0) {
            btnLowStock.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; " +
                                 "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        } else {
            btnLowStock.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151; " +
                                 "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        }

        // Depreciation alert button
        long totalDeprAlerts = cookwareMaster.stream()
                .filter(c -> !"OK".equals(c.getDepreciationStatus())).count();
        if (totalDeprAlerts > 0) {
            btnDepreciationAlert.setStyle("-fx-background-color: #e65100; -fx-text-fill: white; " +
                                          "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");
        } else {
            btnDepreciationAlert.setStyle("-fx-background-color: #f3f4f6; -fx-text-fill: #374151; " +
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
        filteredCookware.setPredicate(cw ->
                query.isEmpty()
                || cw.getName().toLowerCase().contains(query)
                || (cw.getBatchNo() != null && cw.getBatchNo().toLowerCase().contains(query)));
    }

    private void clearFilter() {
        filteredIngredients.setPredicate(p -> true);
        filteredPackaging.setPredicate(p -> true);
        filteredCookware.setPredicate(p -> true);
    }

    // ── Add dialog — routes by active tab ─────────────────────────────────────
    @FXML
    private void openAddDialog() {
        Tab selected = tabPane.getSelectionModel().getSelectedItem();
        if (selected == tabPackaging) {
            openAddPackagingDialog();
        } else if (selected == tabCookware) {
            openAddCookwareDialog();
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

    // ── Cookware CRUD ─────────────────────────────────────────────────────────
    private void openAddCookwareDialog() {
        Dialog<Cookware> dialog = buildCookwareDialog(null);
        dialog.setTitle("Add Cookware");
        dialog.showAndWait().ifPresent(cw -> {
            try { cookwareDao.addCookware(cw); loadCookware(); }
            catch (SQLException e) { showError("Failed to add cookware", e.getMessage()); }
        });
    }

    private void openEditCookwareDialog(Cookware existing) {
        Dialog<Cookware> dialog = buildCookwareDialog(existing);
        dialog.setTitle("Edit Cookware");
        dialog.showAndWait().ifPresent(updated -> {
            try { cookwareDao.updateCookware(updated); loadCookware(); }
            catch (SQLException e) { showError("Failed to update cookware", e.getMessage()); }
        });
    }

    private void confirmDeleteCookware(Cookware cw) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Cookware");
        confirm.setHeaderText("Delete \"" + cw.getName() + "\"?");
        confirm.setContentText("This cannot be undone.");
        confirm.showAndWait().ifPresent(btn -> {
            if (btn == ButtonType.OK) {
                try { cookwareDao.deleteCookware(cw.getId()); loadCookware(); }
                catch (SQLException e) { showError("Failed to delete cookware", e.getMessage()); }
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

    // ── Depreciation alert ────────────────────────────────────────────────────
    @FXML
    private void showDepreciationAlert() {
        try {
            // Items overdue or due within 30 days
            List<Cookware> alerts = cookwareDao.getDepreciationAlerts(30);

            if (alerts.isEmpty()) {
                Alert info = new Alert(Alert.AlertType.INFORMATION);
                info.setTitle("Depreciation Status");
                info.setHeaderText("All cookware is within its depreciation period.");
                info.show();
                return;
            }

            StringBuilder sb = new StringBuilder();
            long overdue = alerts.stream().filter(c -> "OVERDUE".equals(c.getDepreciationStatus())).count();
            long soon    = alerts.stream().filter(c -> "DUE SOON".equals(c.getDepreciationStatus())).count();

            if (overdue > 0) {
                sb.append("── Overdue (past replacement date) ──\n");
                for (Cookware cw : alerts) {
                    if (!"OVERDUE".equals(cw.getDepreciationStatus())) continue;
                    LocalDate d = cw.getDepreciationDate();
                    sb.append(String.format("• %s [Batch %s] — was due %s (%d days ago) | Qty: %d%n",
                            cw.getName(),
                            cw.getBatchNo(),
                            d != null ? d.format(DATE_FMT) : "N/A",
                            Math.abs(cw.getDaysUntilDepreciation()),
                            cw.getQuantity()));
                }
            }
            if (soon > 0) {
                if (sb.length() > 0) sb.append("\n");
                sb.append("── Due Soon (within 30 days) ──\n");
                for (Cookware cw : alerts) {
                    if (!"DUE SOON".equals(cw.getDepreciationStatus())) continue;
                    LocalDate d = cw.getDepreciationDate();
                    sb.append(String.format("• %s [Batch %s] — due %s (%d days left) | Qty: %d%n",
                            cw.getName(),
                            cw.getBatchNo(),
                            d != null ? d.format(DATE_FMT) : "N/A",
                            cw.getDaysUntilDepreciation(),
                            cw.getQuantity()));
                }
            }

            Alert alert = new Alert(Alert.AlertType.WARNING);
            alert.setTitle("Cookware Depreciation Alert");
            alert.setHeaderText(overdue + " overdue, " + soon + " due soon:");
            alert.setContentText(sb.toString());
            alert.getDialogPane().setMinWidth(520);
            alert.show();

        } catch (SQLException e) {
            showError("Failed to fetch depreciation alerts", e.getMessage());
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

    // ── Column setup — cookware ───────────────────────────────────────────────
    private void setupCookwareColumns() {
        cColName.setCellValueFactory(new PropertyValueFactory<>("name"));
        cColQty.setCellValueFactory(new PropertyValueFactory<>("quantity"));
        cColBatchNo.setCellValueFactory(new PropertyValueFactory<>("batchNo"));

        // Date Bought — formatted display
        cColDateBought.setCellValueFactory(new PropertyValueFactory<>("dateBought"));
        cColDateBought.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(LocalDate val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : val.format(DATE_FMT));
            }
        });

        // Depreciation period — show as "X months" or "X yr Y mo"
        cColDeprMonths.setCellValueFactory(new PropertyValueFactory<>("depreciationMonths"));
        cColDeprMonths.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Integer val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                int yrs = val / 12;
                int mos = val % 12;
                if (yrs == 0)       setText(mos + " mo");
                else if (mos == 0)  setText(yrs + " yr");
                else                setText(yrs + " yr " + mos + " mo");
            }
        });

        // Depreciation date — derived, formatted
        cColDeprDate.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(LocalDate val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); return; }
                Cookware cw = getTableView().getItems().get(getIndex());
                LocalDate d = cw.getDepreciationDate();
                setText(d != null ? d.format(DATE_FMT) : "—");
            }
        });

        // Purchase cost
        cColCost.setCellValueFactory(new PropertyValueFactory<>("purchaseCost"));
        cColCost.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                setText(empty || val == null ? null : String.format("₱ %.2f", val));
            }
        });

        // Current value (derived)
        cColValue.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); return; }
                Cookware cw = getTableView().getItems().get(getIndex());
                setText(String.format("₱ %.2f", cw.getCurrentValue()));
            }
        });

        // Condition
        cColCondition.setCellValueFactory(new PropertyValueFactory<>("condition"));
        cColCondition.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); setStyle(""); return; }
                setText(val);
                switch (val) {
                    case Cookware.STATUS_GOOD         -> setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;");
                    case Cookware.STATUS_NEEDS_REPAIR -> setStyle("-fx-text-fill: #f57c00; -fx-font-weight: bold;");
                    case Cookware.STATUS_CONDEMNED    -> setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;");
                    default                           -> setStyle("");
                }
            }
        });

        // Depreciation status (derived)
        cColDeprStatus.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setText(null); setStyle(""); return; }
                Cookware cw = getTableView().getItems().get(getIndex());
                String status = cw.getDepreciationStatus();
                switch (status) {
                    case "OVERDUE"  -> { setText("🔴 OVERDUE");  setStyle("-fx-text-fill: #e53935; -fx-font-weight: bold;"); }
                    case "DUE SOON" -> { setText("🟡 DUE SOON"); setStyle("-fx-text-fill: #f57c00; -fx-font-weight: bold;"); }
                    default         -> { setText("🟢 OK");       setStyle("-fx-text-fill: #43a047; -fx-font-weight: bold;"); }
                }
            }
        });

        // Actions
        cColActions.setCellFactory(col -> new TableCell<>() {
            private final Button btnEdit   = new Button("Edit");
            private final Button btnDelete = new Button("Delete");
            private final HBox   box       = new HBox(6, btnEdit, btnDelete);
            {
                btnEdit.setStyle("-fx-background-color: #1976d2; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnDelete.setStyle("-fx-background-color: #e53935; -fx-text-fill: white; -fx-font-size: 11px; -fx-cursor: hand;");
                btnEdit.setOnAction(e   -> openEditCookwareDialog(getTableView().getItems().get(getIndex())));
                btnDelete.setOnAction(e -> confirmDeleteCookware(getTableView().getItems().get(getIndex())));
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

    private Dialog<Cookware> buildCookwareDialog(Cookware existing) {
        Dialog<Cookware> dialog = new Dialog<>();
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        dialog.getDialogPane().setMinWidth(420);

        TextField        tfName       = new TextField();
        TextField        tfQty        = new TextField();
        TextField        tfBatchNo    = new TextField();
        DatePicker       dpDateBought = new DatePicker();
        TextField        tfDeprMonths = new TextField();
        TextField        tfCost       = new TextField();
        ComboBox<String> cbCondition  = new ComboBox<>(FXCollections.observableArrayList(
                Cookware.STATUS_GOOD, Cookware.STATUS_NEEDS_REPAIR, Cookware.STATUS_CONDEMNED));
        TextArea         taNotes      = new TextArea();

        dpDateBought.setPromptText("Select date");
        cbCondition.setPromptText("Select condition");
        taNotes.setPromptText("Optional remarks...");
        taNotes.setPrefRowCount(2);
        taNotes.setWrapText(true);
        tfDeprMonths.setPromptText("e.g. 24 (= 2 years)");

        // Live preview label for depreciation date
        Label lblDeprPreview = new Label("Replace by: —");
        lblDeprPreview.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 11px;");
        Runnable updatePreview = () -> {
            LocalDate bd = dpDateBought.getValue();
            String mo = tfDeprMonths.getText().trim();
            if (bd != null && mo.matches("\\d+")) {
                try {
                    int months = Integer.parseInt(mo);
                    LocalDate deprDate = bd.plusMonths(months);
                    lblDeprPreview.setText("Replace by: " + deprDate.format(DATE_FMT));
                } catch (NumberFormatException ignored) {
                    lblDeprPreview.setText("Replace by: —");
                }
            } else {
                lblDeprPreview.setText("Replace by: —");
            }
        };
        dpDateBought.valueProperty().addListener((o, a, b) -> updatePreview.run());
        tfDeprMonths.textProperty().addListener((o, a, b) -> updatePreview.run());

        if (existing != null) {
            tfName.setText(existing.getName());
            tfQty.setText(String.valueOf(existing.getQuantity()));
            tfBatchNo.setText(existing.getBatchNo());
            dpDateBought.setValue(existing.getDateBought());
            tfDeprMonths.setText(String.valueOf(existing.getDepreciationMonths()));
            tfCost.setText(String.valueOf(existing.getPurchaseCost()));
            cbCondition.setValue(existing.getCondition());
            taNotes.setText(existing.getNotes() != null ? existing.getNotes() : "");
            updatePreview.run();
        }

        GridPane grid = buildFormGrid();
        grid.add(new Label("Cookware Name:"),         0, 0); grid.add(tfName,       1, 0);
        grid.add(new Label("Quantity:"),              0, 1); grid.add(tfQty,        1, 1);
        grid.add(new Label("Batch No.:"),             0, 2); grid.add(tfBatchNo,    1, 2);
        grid.add(new Label("Date Bought:"),           0, 3); grid.add(dpDateBought, 1, 3);
        grid.add(new Label("Depreciation (months):"), 0, 4); grid.add(tfDeprMonths, 1, 4);
        grid.add(new Label(""),                       0, 5); grid.add(lblDeprPreview,1, 5);
        grid.add(new Label("Purchase Cost (₱):"),    0, 6); grid.add(tfCost,       1, 6);
        grid.add(new Label("Condition:"),             0, 7); grid.add(cbCondition,  1, 7);
        grid.add(new Label("Notes:"),                 0, 8); grid.add(taNotes,      1, 8);
        dialog.getDialogPane().setContent(grid);

        Button okButton = (Button) dialog.getDialogPane().lookupButton(ButtonType.OK);
        okButton.setDisable(true);
        Runnable validate = () -> okButton.setDisable(
                tfName.getText().isBlank()       ||
                tfQty.getText().isBlank()         ||
                dpDateBought.getValue() == null  ||
                tfDeprMonths.getText().isBlank() ||
                tfCost.getText().isBlank()        ||
                cbCondition.getValue() == null);
        tfName.textProperty().addListener((o, a, b) -> validate.run());
        tfQty.textProperty().addListener((o, a, b) -> validate.run());
        dpDateBought.valueProperty().addListener((o, a, b) -> validate.run());
        tfDeprMonths.textProperty().addListener((o, a, b) -> validate.run());
        tfCost.textProperty().addListener((o, a, b) -> validate.run());
        cbCondition.valueProperty().addListener((o, a, b) -> validate.run());

        dialog.setResultConverter(btn -> {
            if (btn != ButtonType.OK) return null;
            try {
                return new Cookware(
                        existing != null ? existing.getId() : 0,
                        tfName.getText().trim(),
                        dpDateBought.getValue(),
                        tfBatchNo.getText().trim(),
                        Integer.parseInt(tfDeprMonths.getText().trim()),
                        Double.parseDouble(tfCost.getText().trim()),
                        Integer.parseInt(tfQty.getText().trim()),
                        cbCondition.getValue(),
                        taNotes.getText().trim()
                );
            } catch (NumberFormatException e) {
                showError("Invalid input", "Quantity, Depreciation months, and Cost must be valid numbers.");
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
    public void triggerIngredientDeduction(String menuItemName, int quantity) {
        try { ingredientDao.deductStockForMenuItem(menuItemName, quantity); loadIngredients(); }
        catch (SQLException e) { showError("Ingredient deduction failed", e.getMessage()); }
    }

    public void triggerPackagingDeduction(String menuItemName, int quantity) {
        try { packagingDao.deductStockForMenuItem(menuItemName, quantity); loadPackaging(); }
        catch (SQLException e) { showError("Packaging deduction failed", e.getMessage()); }
    }

    /** Legacy alias — keeps existing OrderController calls working. */
    public void triggerDeduction(String menuItemName, int quantity) {
        triggerIngredientDeduction(menuItemName, quantity);
    }
}
