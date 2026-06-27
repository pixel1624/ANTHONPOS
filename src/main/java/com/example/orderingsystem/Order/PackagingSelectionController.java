package com.example.orderingsystem.Order;

import com.example.orderingsystem.Inventory.Packaging;
import com.example.orderingsystem.Inventory.PackagingDAO;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.stage.Stage;

import java.sql.SQLException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Controller for the packaging selection dialog.
 *
 * Usage:
 *   1. Load PackagingSelection.fxml into a new Stage.
 *   2. Call setCartItem(cartItem) before showing the stage.
 *   3. After stage.showAndWait(), call getConfirmed() and getResult().
 */
public class PackagingSelectionController {

    @FXML private Label     headerLabel;
    @FXML private Label     itemNameLabel;
    @FXML private TextField searchField;

    /** The HBox inside the ScrollPane that holds category filter buttons. */
    @FXML private HBox categoryFilterBox;

    @FXML private TableView<Packaging>            packagingTable;
    @FXML private TableColumn<Packaging, String>  nameCol;
    @FXML private TableColumn<Packaging, Double>  stockCol;
    @FXML private TableColumn<Packaging, String>  unitCol;
    @FXML private TableColumn<Packaging, Double>  qtyInputCol;

    @FXML private Label selectionSummaryLabel;

    // ── State ─────────────────────────────────────────────────────────────────

    private CartItem cartItem;
    private boolean  confirmed = false;

    /** packaging_id → quantity the cashier entered */
    private final Map<Integer, Double> quantities = new HashMap<>();

    private final ObservableList<Packaging> allPackaging = FXCollections.observableArrayList();
    private FilteredList<Packaging> filtered;

    /** Currently selected category; null = "All" */
    private String selectedCategory = null;

    // Styles for category filter buttons
    private static final String STYLE_ACTIVE =
            "-fx-background-color: #111111; -fx-text-fill: white; " +
            "-fx-font-size: 12px; -fx-font-weight: bold; " +
            "-fx-background-radius: 20; -fx-cursor: hand; -fx-padding: 5 14;";
    private static final String STYLE_INACTIVE =
            "-fx-background-color: #e5e7eb; -fx-text-fill: #374151; " +
            "-fx-font-size: 12px; -fx-font-weight: bold; " +
            "-fx-background-radius: 20; -fx-cursor: hand; -fx-padding: 5 14;";

    // ── Init ──────────────────────────────────────────────────────────────────

    @FXML
    public void initialize() {
        setupTable();
        setupSearch();
        loadPackaging();
    }

    /** Call this before showAndWait(). Pre-populates the cashier's previous selections. */
    public void setCartItem(CartItem item) {
        this.cartItem = item;
        itemNameLabel.setText("for: " + item.getName());

        // Pre-fill quantities from existing selections on this cart item
        for (SelectedPackaging sp : item.getSelectedPackaging()) {
            quantities.put(sp.getId(), sp.getQuantity());
        }
        refreshSummary();
        packagingTable.refresh();
    }

    // ── Table setup ───────────────────────────────────────────────────────────

    private void setupTable() {
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getName()));

        stockCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().getQuantity()).asObject());
        stockCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double qty, boolean empty) {
                super.updateItem(qty, empty);
                if (empty || qty == null) { setText(null); setStyle(""); return; }
                Packaging p = getTableView().getItems().get(getIndex());
                setText(String.format("%.2f", qty));
                if (p.isLowStock()) setStyle("-fx-text-fill: #dc2626; -fx-font-weight: bold;");
                else                setStyle("");
            }
        });

        unitCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().getUnit()));

        // Editable spinner column
        qtyInputCol.setCellFactory(col -> new TableCell<>() {
            private final Spinner<Double> spinner = new Spinner<>(0.0, 9999.0, 0.0, 1.0);
            private final HBox box = new HBox(spinner);
            {
                spinner.setEditable(true);
                spinner.setPrefWidth(100);
                spinner.getEditor().setStyle("-fx-font-size: 12px;");
                spinner.valueProperty().addListener((obs, oldVal, newVal) -> {
                    if (getIndex() < 0 || getIndex() >= getTableView().getItems().size()) return;
                    Packaging p = getTableView().getItems().get(getIndex());
                    if (newVal != null && newVal > 0) {
                        quantities.put(p.getId(), newVal);
                    } else {
                        quantities.remove(p.getId());
                    }
                    refreshSummary();
                });
            }

            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty) { setGraphic(null); return; }
                Packaging p = getTableView().getItems().get(getIndex());
                double current = quantities.getOrDefault(p.getId(), 0.0);

                // Update spinner silently (avoid listener loop)
                SpinnerValueFactory.DoubleSpinnerValueFactory f =
                        new SpinnerValueFactory.DoubleSpinnerValueFactory(0.0, 9999.0, current, 1.0);
                spinner.setValueFactory(f);
                setGraphic(box);
            }
        });
        qtyInputCol.setCellValueFactory(d ->
                new SimpleDoubleProperty(quantities.getOrDefault(d.getValue().getId(), 0.0)).asObject());
    }

    private void setupSearch() {
        filtered = new FilteredList<>(allPackaging, p -> true);
        packagingTable.setItems(filtered);

        searchField.textProperty().addListener((obs, oldVal, newVal) -> applyFilter());
    }

    private void loadPackaging() {
        try {
            allPackaging.setAll(new PackagingDAO().getAllPackaging());
            buildCategoryButtons();
        } catch (SQLException e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to load packaging inventory.").show();
        }
    }

    // ── Category filter ───────────────────────────────────────────────────────

    /**
     * Builds the "All" button plus one button per distinct category found in
     * the loaded packaging list.  Categories that are blank/null are grouped
     * under "Uncategorized".
     */
    private void buildCategoryButtons() {
        categoryFilterBox.getChildren().clear();

        // Collect distinct, non-blank categories (sorted); blank → "Uncategorized"
        List<String> categories = allPackaging.stream()
                .map(p -> {
                    String c = p.getCategory();
                    return (c == null || c.isBlank()) ? "Uncategorized" : c.trim();
                })
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        // "All" button first
        Button allBtn = makeCategoryButton("All", true);
        allBtn.setOnAction(e -> selectCategory(null, categoryFilterBox));
        categoryFilterBox.getChildren().add(allBtn);

        // One button per category
        for (String cat : categories) {
            Button btn = makeCategoryButton(cat, false);
            btn.setOnAction(e -> selectCategory(cat, categoryFilterBox));
            categoryFilterBox.getChildren().add(btn);
        }
    }

    private Button makeCategoryButton(String label, boolean active) {
        Button btn = new Button(label);
        btn.setStyle(active ? STYLE_ACTIVE : STYLE_INACTIVE);
        return btn;
    }

    /**
     * Selects a category, updates button styles, and re-applies the filter.
     *
     * @param category  null = "All"; otherwise the category name (may be "Uncategorized")
     * @param filterBox the HBox containing the buttons, used to update styles
     */
    private void selectCategory(String category, HBox filterBox) {
        selectedCategory = category;

        // Update button styles
        filterBox.getChildren().forEach(node -> {
            if (node instanceof Button btn) {
                boolean isActive;
                if (category == null) {
                    isActive = btn.getText().equals("All");
                } else {
                    isActive = btn.getText().equals(category);
                }
                btn.setStyle(isActive ? STYLE_ACTIVE : STYLE_INACTIVE);
            }
        });

        applyFilter();
    }

    /**
     * Combines the search-field text filter with the selected category filter.
     */
    private void applyFilter() {
        String kw = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase();

        filtered.setPredicate(p -> {
            // ── Category check ──
            if (selectedCategory != null) {
                String pCat = (p.getCategory() == null || p.getCategory().isBlank())
                        ? "Uncategorized"
                        : p.getCategory().trim();
                if (!pCat.equalsIgnoreCase(selectedCategory)) return false;
            }

            // ── Search-text check ──
            if (!kw.isEmpty()) {
                return p.getName().toLowerCase().contains(kw)
                        || p.getUnit().toLowerCase().contains(kw);
            }

            return true;
        });
    }

    // ── Summary label ─────────────────────────────────────────────────────────

    private void refreshSummary() {
        if (quantities.isEmpty()) {
            selectionSummaryLabel.setText("None");
            return;
        }
        // Build "2x Box, 1x Bag" style summary
        String text = allPackaging.stream()
                .filter(p -> quantities.containsKey(p.getId()) && quantities.get(p.getId()) > 0)
                .map(p -> {
                    double qty = quantities.get(p.getId());
                    String qtyStr = (qty == Math.floor(qty))
                            ? String.valueOf((int) qty)
                            : String.format("%.1f", qty);
                    return qtyStr + "x " + p.getName();
                })
                .collect(Collectors.joining(", "));
        selectionSummaryLabel.setText(text.isEmpty() ? "None" : text);
    }

    // ── Button handlers ───────────────────────────────────────────────────────

    @FXML
    private void handleClear() {
        quantities.clear();
        refreshSummary();
        packagingTable.refresh();
    }

    @FXML
    private void handleCancel() {
        confirmed = false;
        closeStage();
    }

    @FXML
    private void handleConfirm() {
        confirmed = true;
        closeStage();
    }

    private void closeStage() {
        Stage stage = (Stage) packagingTable.getScene().getWindow();
        stage.close();
    }

    // ── Result accessors (call after showAndWait) ─────────────────────────────

    public boolean isConfirmed() { return confirmed; }

    /**
     * Returns the list of SelectedPackaging the cashier chose.
     * Only includes items where qty > 0.
     */
    public List<SelectedPackaging> getResult() {
        List<SelectedPackaging> result = new ArrayList<>();
        for (Packaging p : allPackaging) {
            Double qty = quantities.get(p.getId());
            if (qty != null && qty > 0) {
                result.add(new SelectedPackaging(p, qty));
            }
        }
        return result;
    }
}
