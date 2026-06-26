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

        searchField.textProperty().addListener((obs, oldVal, newVal) -> {
            String kw = newVal == null ? "" : newVal.trim().toLowerCase();
            filtered.setPredicate(p ->
                    kw.isEmpty() || p.getName().toLowerCase().contains(kw)
                            || p.getUnit().toLowerCase().contains(kw)
            );
        });
    }

    private void loadPackaging() {
        try {
            allPackaging.setAll(new PackagingDAO().getAllPackaging());
        } catch (SQLException e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Failed to load packaging inventory.").show();
        }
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
