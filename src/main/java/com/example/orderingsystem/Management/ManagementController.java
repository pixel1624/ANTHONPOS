package com.example.orderingsystem.Management;

import com.example.orderingsystem.AddFood.FoodPageController;
import com.example.orderingsystem.Auth.UserManagementController;
import com.example.orderingsystem.Cache.AppCache;
import com.example.orderingsystem.Database.DatabaseConnection;
import com.example.orderingsystem.MenuManagement.Category;
import com.example.orderingsystem.MenuManagement.CategoryDAO;
import com.example.orderingsystem.Order.Order;
import com.example.orderingsystem.Order.OrderDAO;
import com.example.orderingsystem.Order.OrderDetail;
import com.example.orderingsystem.SalesReport.SalesReportDAO;
import com.example.orderingsystem.SalesReport.SalesReportExcelExporter;
import com.example.orderingsystem.SalesReport.SalesReportModel;
import com.example.orderingsystem.SalesReport.SalesReportPDFExporter;
import com.example.orderingsystem.SalesReport.SalesReportService;
import com.example.orderingsystem.AddFood.FoodPageController;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import com.example.orderingsystem.Home.MainController;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.image.Image;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;
import com.example.orderingsystem.Reservation.PackageDAO;
import com.example.orderingsystem.Reservation.PackageRequirementDAO;

import java.io.File;
import java.sql.*;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public class ManagementController implements MainController.Refreshable {

    // ── Menu Management ───────────────────────────────────────────────────
    @FXML private ListView<Category> categoryList;
    @FXML private Label statusLabel;
    private final ObservableList<Category> categories = FXCollections.observableArrayList();

    // ── Order History ─────────────────────────────────────────────────────
    @FXML private TableView<Order>            ordersTable;
    @FXML private TableColumn<Order, Integer> orderIdCol;
    @FXML private TableColumn<Order, String>  orderCustomerCol;
    @FXML private TableColumn<Order, String>  orderDateCol;
    @FXML private TableColumn<Order, Double>  orderTotalCol;
    @FXML private TableColumn<Order, String>  orderNotesCol;
    @FXML private TableColumn<Order, String>  orderStatusCol;
    @FXML private TableColumn<Order, String>  orderPaymentCol;
    @FXML private TableColumn<Order, String>  orderGcashCol;
    @FXML private TableColumn<Order, Double>  orderReceivedCol;
    @FXML private TableColumn<Order, Double>  orderChangeCol;
    @FXML private TableColumn<Order, Void>    orderActionsCol;

    @FXML private TableView<OrderDetail>            detailsTable;
    @FXML private TableColumn<OrderDetail, String>  detailNameCol;
    @FXML private TableColumn<OrderDetail, Integer> detailQtyCol;
    @FXML private TableColumn<OrderDetail, Double>  detailPriceCol;
    @FXML private TableColumn<OrderDetail, Double>  detailSubtotalCol;

    @FXML private Label selectedOrderLabel;

    private final ObservableList<Order>       orders  = FXCollections.observableArrayList();
    private final ObservableList<OrderDetail> details = FXCollections.observableArrayList();

    // ── Reservation History ───────────────────────────────────────────────
    @FXML private TableView<ResHistoryRow>            resHistTable;
    @FXML private TableColumn<ResHistoryRow, String>  rhNameCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhTypeCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhDateCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhPackageCol;
    @FXML private TableColumn<ResHistoryRow, Integer> rhGuestsCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhAddressCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhPaymentCol;
    @FXML private TableColumn<ResHistoryRow, Double>  rhPriceCol;
    @FXML private TableColumn<ResHistoryRow, Double>  rhAmountPaidCol;
    @FXML private TableColumn<ResHistoryRow, Double>  rhBalanceCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhPaymentTypeCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhStatusCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhCompletedCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhNotesCol;
    @FXML private TableColumn<ResHistoryRow, String>  rhContactCol;
    @FXML private TableColumn<ResHistoryRow, Void>    rhActionsCol;
    @FXML private TableColumn<Order, String>  orderPhoneCol;
    @FXML private TableColumn<Order, String>  orderLocationCol;
    @FXML private TableColumn<Order, String>  orderDeliveryCol;
    @FXML private TableColumn<Order, String>  orderDeliveredCol;

    @FXML private TextField        rhSearchName;
    @FXML private DatePicker       rhDatePicker;
    @FXML private ComboBox<String> rhTypeFilter;
    @FXML private ComboBox<String> rhStatusFilter;

    @FXML private VBox packageListBox;

    @FXML private UserManagementController userManagementController;
    @FXML private Parent userManagement;

    private final ObservableList<ResHistoryRow> resHistRows = FXCollections.observableArrayList();

    // ── Sales Report — Date Filter ────────────────────────────────────────
    @FXML private ToggleButton btnToday, btnThisWeek, btnThisMonth, btnCustom;
    @FXML private ToggleGroup  dateToggleGroup;
    @FXML private DatePicker   startDatePicker, endDatePicker;
    @FXML private HBox         customDateBox;
    @FXML private Label        lblCurrentRange;
    @FXML private Button       btnRefresh;
    @FXML private Label        lblLastRefresh;

    @FXML private ToggleButton btnToggleRefresh;

    // ── Sales Report — Dashboard KPI Labels ──────────────────────────────
    @FXML private Label kpiSalesToday, kpiSalesWeek, kpiSalesMonth;
    @FXML private Label kpiTotalOrders, kpiTotalReservations, kpiAvgOrder;
    @FXML private Label kpiPending, kpiCompleted, kpiCancelled;
    @FXML private Label kpiFoodRevenue, kpiResRevenue, kpiTotalRevenue;

    // ── Regular Order KPIs ────────────────────────────────────────────────
    @FXML private Label kpiRegularOrderCount;
    @FXML private Label kpiRegularOrderRevenue;
    @FXML private Label kpiRegularOrderPending;
    @FXML private Label kpiRegularOrderCompleted;
    @FXML private Label kpiRegularOrderCancelled;
    @FXML private Label kpiRegularOrderAvg;

    // ── Food Reservation KPIs ─────────────────────────────────────────────
    @FXML private Label kpiFoodResCount;
    @FXML private Label kpiFoodResRevenue;
    @FXML private Label kpiFoodResPending;
    @FXML private Label kpiFoodResCompleted;
    @FXML private Label kpiFoodResCancelled;
    @FXML private Label kpiFoodResAvg;

    // ── Event Reservation KPIs ────────────────────────────────────────────
    @FXML private Label kpiEventResCount;
    @FXML private Label kpiEventResRevenue;
    @FXML private Label kpiEventResPending;
    @FXML private Label kpiEventResCompleted;
    @FXML private Label kpiEventResCancelled;
    @FXML private Label kpiEventResAvg;

    // ── Sales Report — Order Sales Table ─────────────────────────────────
    @FXML private TableView<SalesReportModel.OrderSalesRow> orderSalesTable;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, String>  colOrderDate;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Integer> colOrderCount;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Double>  colOrderRevenue;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Integer> colOrderRegularCount;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Integer> colOrderFoodResCount;
    @FXML private Label lblOrderTotalRevenue, lblOrderTotalCount, lblOrderAvg;

    // ── Sales Report — Reservation Sales Table ────────────────────────────
    @FXML private TableView<SalesReportModel.ReservationSalesRow> resSalesTable;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, String>  colResPackage;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, Integer> colResBookings;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, Double>  colResRevenue;
    @FXML private Label lblResTotalRevenue, lblResEvents, lblResAvg;

    // ── Combined Revenue Table ─────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.CombinedRevenueRow> combinedTable;
    @FXML private TableColumn<SalesReportModel.CombinedRevenueRow, String> colCombinedSource;
    @FXML private TableColumn<SalesReportModel.CombinedRevenueRow, Double> colCombinedRevenue;

    // ── Product Table ─────────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.ProductPerformanceRow> productTable;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, String>  colProductName;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, Integer> colProductQty;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, Double>  colProductRevenue;

    // ── Payment Table ─────────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.PaymentMethodRow> paymentTable;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, String>  colPaymentMethod;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, Double>  colPaymentRevenue;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, Integer> colPaymentCount;

    // ── Ingredient Cost Table ─────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.IngredientCostRow> ingredientTable;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, String> colIngredient;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, Double> colIngQty;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, String> colIngUnit;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, Double> colIngCost;
    @FXML private Label lblIngTotalCost;

    // ── Packaging Cost Table ──────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.PackagingCostRow> packagingTable;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, String> colPackagingItem;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, Double> colPkgQty;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, String> colPkgUnit;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, Double> colPkgCost;
    @FXML private Label lblPkgTotalCost;

    // ── Gross Profit ──────────────────────────────────────────────────────
    @FXML private Label gpFoodRevenue, gpEventRevenue, gpIngCost, gpPkgCost, gpProfit, gpMargin, gpTotalIncome;
    @FXML private ProgressBar gpMarginBar;

    // ── Reservation Status Tables ─────────────────────────────────────────
    @FXML private TableView<SalesReportModel.ReservationStatusRow> resStatusTable;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, String>  colResStatus;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, Integer> colResStatusCount;

    @FXML private TableView<SalesReportModel.ReservationStatusRow> foodResStatusTable;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, String>  colFoodResStatus;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, Integer> colFoodResStatusCount;

    // ── Charts — replaced PieChart with custom Pane containers ───────────
    @FXML private LineChart<String, Number> revenueLineChart;
    @FXML private BarChart<String, Number>  bestSellerBarChart;

    // These Panes replace the broken PieChart FXML nodes — declared as @FXML
    // to bind to fx:id in the FXML. Each holds a custom-drawn pie + legend.
    @FXML private Pane paymentPiePane;
    @FXML private Pane revenueSourcePiePane;
    @FXML private Pane resStatusPiePane;

    // ── Loading Overlay ───────────────────────────────────────────────────
    @FXML private StackPane loadingOverlay;
    @FXML private Label     lblLoading;
    @FXML private TabPane   reportTabPane;

    // ── Internal State ────────────────────────────────────────────────────
    private final SalesReportService       salesService = new SalesReportService();
    private final SalesReportExcelExporter csvExporter  = new SalesReportExcelExporter();
    private final SalesReportPDFExporter   pdfExporter  = new SalesReportPDFExporter();

    private LocalDate currentStartDate = LocalDate.now();
    private LocalDate currentEndDate   = LocalDate.now();

    private Timeline autoRefreshTimeline;
    private boolean  refreshPaused = false;

    private SalesReportModel.DashboardSummary              cachedSummary;
    private List<SalesReportModel.OrderSalesRow>           cachedOrders;
    private List<SalesReportModel.ReservationSalesRow>     cachedResSales;
    private List<SalesReportModel.ProductPerformanceRow>   cachedProducts;
    private List<SalesReportModel.IngredientCostRow>       cachedIngredients;
    private List<SalesReportModel.PackagingCostRow>        cachedPackaging;
    private List<SalesReportModel.PaymentMethodRow>        cachedPayments;
    private SalesReportModel.GrossProfit                   cachedGrossProfit;
    private List<SalesReportModel.ReservationStatusRow>    cachedResStatus;
    private List<SalesReportModel.ReservationStatusRow>    cachedFoodResStatus;
    private List<SalesReportModel.MonthlyTrendRow>         cachedMonthlyTrend;

    private final ObservableList<SalesReportModel.OrderSalesRow>        orderSalesList    = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationSalesRow>  resSalesList      = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.CombinedRevenueRow>   combinedList      = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ProductPerformanceRow> productList      = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PaymentMethodRow>     paymentList       = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.IngredientCostRow>    ingredientList    = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PackagingCostRow>     packagingList     = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationStatusRow> resStatusList     = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationStatusRow> foodResStatusList = FXCollections.observableArrayList();

    // ── Color palettes ────────────────────────────────────────────────────
    private static final String[] BAR_COLORS = {
            "#3b82f6", "#22c55e", "#f97316", "#a855f7", "#ef4444",
            "#14b8a6", "#f59e0b", "#ec4899", "#06b6d4", "#84cc16",
            "#8b5cf6", "#10b981", "#fb923c", "#e11d48", "#0ea5e9",
            "#d946ef", "#65a30d", "#f43f5e", "#7c3aed", "#0891b2"
    };

    // Pie palettes — index-stable so colors never shift between refreshes
    private static final Color[] PAYMENT_COLORS = {
            Color.web("#22c55e"), Color.web("#3b82f6"), Color.web("#6b7280"),
            Color.web("#f59e0b"), Color.web("#ef4444"), Color.web("#16a34a"),
            Color.web("#111111")
    };
    private static final Color[] REVENUE_SOURCE_COLORS = {
            Color.web("#3b82f6"), Color.web("#22c55e"), Color.web("#000000")
    };
    private static final Color[] STATUS_COLORS_MAP_ORDER = {
            // Completed, Pending, Confirmed, Cancelled, fallback
    };

    private static final DateTimeFormatter FORMATTER   = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter TIME_FMT    = DateTimeFormatter.ofPattern("HH:mm:ss");

    // ══════════════════════════════════════════════════════════════════════
    // Initialize
    // ══════════════════════════════════════════════════════════════════════

    @FXML
    public void initialize() {
        setupMenuManagement();
        setupOrdersTable();
        setupDetailsTable();
        loadAllOrders();
        setupResHistoryTable();
        loadResHistory(null, null, null, null);
        setupPackageManagement();
        Platform.runLater(this::setupIncludedUserManagementStyles);

        ordersTable.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldVal, newVal) -> { if (newVal != null) loadOrderDetails(newVal); });

        setupSalesReportTableColumns();
        setupSalesDateFilter();
        setupSalesAutoRefresh();
        setupToggleRefreshButton();
        setupReportTabSizing();
        applyDateRange(SalesReportModel.DateRangeType.TODAY);
    }


    /**
     * Keeps the selected sales-report tab only as tall as its own content.
     * This prevents shorter tabs from inheriting the height of the Charts tab
     * and leaving a large unused gray area underneath their content.
     */
    @Override
    public void refresh() {
        loadCategories();
        loadAllOrders();
        loadResHistory(null, null, null, null);
        loadPackages();
        loadAllSalesData();
    }

    private void setupReportTabSizing() {
        if (reportTabPane == null) return;

        Runnable resize = () -> Platform.runLater(() -> {
            int index = reportTabPane.getSelectionModel().getSelectedIndex();
            double height = switch (index) {
                case 0 -> 455;   // Orders
                case 1 -> 1140;  // Reservations (Event Sales + Combined + Event Status + Food Status)
                case 2 -> 625;   // Products
                case 3 -> 650;   // Costs
                case 4 -> 585;   // Profit
                case 5 -> 710;   // Charts
                default -> 600;
            };

            reportTabPane.setMinHeight(height);
            reportTabPane.setPrefHeight(height);
            reportTabPane.setMaxHeight(height);
        });

        reportTabPane.getSelectionModel().selectedItemProperty().addListener(
                (obs, oldTab, newTab) -> resize.run());
        resize.run();
    }

    private static void setCellTextStyle(TableCell<?, ?> cell, String colorClass, boolean bold) {
        cell.setStyle("");
        cell.getStyleClass().removeAll("cell-black", "cell-green", "cell-blue", "cell-red", "cell-muted", "cell-bold");
        cell.getStyleClass().add(colorClass);
        if (bold) cell.getStyleClass().add("cell-bold");
    }

    private void setupIncludedUserManagementStyles() {
        if (userManagement == null) return;
        Node listNode = userManagement.lookup("#approvedList");
        if (!(listNode instanceof VBox approvedList)) return;

        restyleUserCards(approvedList);
        approvedList.getChildren().addListener((javafx.collections.ListChangeListener<Node>) change ->
                Platform.runLater(() -> restyleUserCards(approvedList)));
    }

    private void restyleUserCards(VBox approvedList) {
        approvedList.setStyle("-fx-background-color: #616161;");
        for (Node node : approvedList.getChildren()) {
            if (!(node instanceof Region card)) continue;
            card.setStyle("-fx-background-color: #f2f2f2; -fx-border-color: black; -fx-border-width: 1; " +
                    "-fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 10 14;");
            styleUserNode(node);
        }
    }

    private void styleUserNode(Node node) {
        if (node instanceof Label label) {
            String text = label.getText() == null ? "" : label.getText().trim();
            if ("ADMIN".equalsIgnoreCase(text)) {
                label.setStyle("-fx-background-color: black; -fx-text-fill: white; -fx-font-weight: bold; " +
                        "-fx-background-radius: 5; -fx-padding: 3 9;");
            } else if ("REGULAR".equalsIgnoreCase(text)) {
                label.setStyle("-fx-background-color: #22c55e; -fx-text-fill: black; -fx-font-weight: bold; " +
                        "-fx-background-radius: 5; -fx-padding: 3 9;");
            } else {
                label.setStyle("-fx-text-fill: black;");
            }
        } else if (node instanceof Button button) {
            String text = button.getText() == null ? "" : button.getText().toLowerCase();
            if (text.contains("change role")) {
                button.setStyle("-fx-background-color: black; -fx-text-fill: white; -fx-font-weight: bold; " +
                        "-fx-background-radius: 6; -fx-cursor: hand; -fx-padding: 6 12;");
            } else if (text.contains("remove")) {
                button.setStyle("-fx-background-color: red; -fx-text-fill: white; -fx-font-weight: bold; " +
                        "-fx-background-radius: 6; -fx-cursor: hand; -fx-padding: 6 12;");
            }
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) styleUserNode(child);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // MENU MANAGEMENT
    // ══════════════════════════════════════════════════════════════════════

    private void setupMenuManagement() {
        categoryList.setItems(categories);
        loadCategories();
        categoryList.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2) {
                Category selected = categoryList.getSelectionModel().getSelectedItem();
                if (selected != null) openFoodPage(selected);
            }
        });
    }

    private void loadCategories() {
        categories.clear();
        categories.addAll(CategoryDAO.getAllCategories());
        setStatus(categories.size() + " categor" +
                (categories.size() == 1 ? "y" : "ies") + " loaded.");
    }

    @FXML private void handleAddCategory() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Add Category");
        dialog.setHeaderText("Create a new menu category");
        dialog.setContentText("Category name:");
        applyDialogIcon(dialog, "Add.png");

        TextField input = dialog.getEditor();
        input.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.isEmpty() && Character.isLowerCase(newVal.charAt(0))) {
                input.setText(Character.toUpperCase(newVal.charAt(0)) + newVal.substring(1));
                input.positionCaret(newVal.length()); // keep cursor at the end
            }
        });

        dialog.showAndWait().ifPresent(name -> {
            name = name.trim();
            if (!name.isEmpty()) {
                CategoryDAO.addCategory(name);
                loadCategories();
                AppCache.getInstance().refreshCategories();
                setStatus("Category \"" + name + "\" added.");
            }
        });
    }

    @FXML private void handleRenameCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) { showWarning("No Selection", "Please select a category to rename.", "Rename.png"); return; }
        TextInputDialog dialog = new TextInputDialog(selected.getName());
        dialog.setTitle("Rename Category");
        dialog.setHeaderText("Rename \"" + selected.getName() + "\"");
        dialog.setContentText("New name:");
        applyDialogIcon(dialog, "Rename.png");

        TextField input = dialog.getEditor();
        input.textProperty().addListener((obs, oldVal, newVal) -> {
            if (newVal != null && !newVal.isEmpty() && Character.isLowerCase(newVal.charAt(0))) {
                input.setText(Character.toUpperCase(newVal.charAt(0)) + newVal.substring(1));
                input.positionCaret(newVal.length());
            }
        });

        dialog.showAndWait().ifPresent(newName -> {
            newName = newName.trim();
            if (!newName.isEmpty() && !newName.equals(selected.getName())) {
                CategoryDAO.renameCategory(selected.getId(), newName);
                loadCategories();
                AppCache.getInstance().refreshCategories();
                setStatus("Category renamed to \"" + newName + "\".");
            }
        });
    }

    @FXML private void handleDeleteCategory() {
        Category selected = categoryList.getSelectionModel().getSelectedItem();
        if (selected == null) { showWarning("No Selection", "Please select a category to delete.", "Delete.png"); return; }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Category");
        confirm.setHeaderText("Delete \"" + selected.getName() + "\"?");
        confirm.setContentText("This will permanently delete the category AND all food items inside it.\nThis action cannot be undone.");
        applyDialogIcon(confirm, "Delete.png");
        Optional<ButtonType> result = confirm.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.OK) {
            CategoryDAO.deleteCategory(selected.getId());
            loadCategories();
            AppCache.getInstance().refreshCategories();
            setStatus("Category \"" + selected.getName() + "\" and its foods deleted.");
        }
    }

    private void openFoodPage(Category category) {
        try {
            // Only one Food Page window at a time — close whichever is open
            if (FoodPageController.currentStage != null) {
                FoodPageController.currentStage.close();
                FoodPageController.currentStage = null;
            }

            FXMLLoader loader = new FXMLLoader(
                    getClass().getResource("/com/example/orderingsystem/AddFood/FoodPage.fxml"));
            Parent root = loader.load();
            Stage stage = new Stage();
            Scene scene = new Scene(root);
            scene.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) stage.close(); });
            stage.setScene(scene);
            stage.setTitle("Foods — " + category.getName());
            FoodPageController controller = loader.getController();
            controller.setCategory(category);

            FoodPageController.currentStage = stage;
            stage.setOnHidden(e -> {
                if (FoodPageController.currentStage == stage) FoodPageController.currentStage = null;
            });

            stage.show();
        } catch (Exception e) {
            e.printStackTrace();
            new Alert(Alert.AlertType.ERROR, "Cannot open Food Page.").show();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // ORDER HISTORY
    // ══════════════════════════════════════════════════════════════════════

    private void setupOrdersTable() {
        ordersTable.setItems(orders);
        ordersTable.setPlaceholder(new Label("No orders found."));

        orderIdCol.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getId()).asObject());
        orderCustomerCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getCustomerName())));
        orderDateCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getOrderDate().format(FORMATTER)));
        orderTotalCol.setCellValueFactory(data -> new SimpleDoubleProperty(data.getValue().getTotalAmount()).asObject());
        orderTotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
            }
        });
        orderNotesCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getNotes())));
        orderNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v); setCellTextStyle(this, "cell-black", false);
            }
        });
        orderStatusCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getStatus()));
        orderStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) { setText(null); setStyle(""); return; }
                setText(status);
                switch (status) {
                    case "Completed" -> setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                    case "Cancelled" -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                    default          -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                }
            }
        });
        orderPaymentCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getPaymentMethod())));
        orderPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                String color = "GCash".equalsIgnoreCase(v) ? "#0077ff" : "#16a34a";
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });
        orderGcashCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getGcashReference())));
        orderGcashCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v); setStyle("-fx-text-fill: #0077ff;");
            }
        });
        orderReceivedCol.setCellValueFactory(data -> new SimpleDoubleProperty(data.getValue().getAmountReceived()).asObject());
        orderReceivedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v == 0) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(String.format("₱%.2f", v)); setCellTextStyle(this, "cell-black", false);
            }
        });
        orderChangeCol.setCellValueFactory(data -> new SimpleDoubleProperty(data.getValue().getChangeAmount()).asObject());
        orderChangeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v == 0) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(String.format("₱%.2f", v)); setStyle("-fx-text-fill: #f59e0b;");
            }
        });
        if (orderPhoneCol != null) {
            orderPhoneCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getPhoneNumber())));
            orderPhoneCol.setCellFactory(col -> new TableCell<>() {
                @Override protected void updateItem(String v, boolean empty) {
                    super.updateItem(v, empty);
                    if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                    setText(v); setCellTextStyle(this, "cell-black", false);
                }
            });
        }
        if (orderLocationCol != null) {
            orderLocationCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getLocation())));
            orderLocationCol.setCellFactory(col -> new TableCell<>() {
                @Override protected void updateItem(String v, boolean empty) {
                    super.updateItem(v, empty);
                    if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                    setText(v); setCellTextStyle(this, "cell-black", false);
                    setWrapText(true);
                }
            });
        }
        if (orderDeliveryCol != null) {
            orderDeliveryCol.setCellValueFactory(data -> new SimpleStringProperty(nullToEmpty(data.getValue().getDeliveryTime())));
            orderDeliveryCol.setCellFactory(col -> new TableCell<>() {
                @Override protected void updateItem(String v, boolean empty) {
                    super.updateItem(v, empty);
                    if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                    setText(v); setStyle("-fx-text-fill: #7c3aed; -fx-font-weight: bold;");
                }
            });
        }
        if (orderDeliveredCol != null) {
            orderDeliveredCol.setCellValueFactory(data ->
                    new SimpleStringProperty(data.getValue().isDelivered() ? "✅ Yes" : "🚚 No"));
            orderDeliveredCol.setCellFactory(col -> new TableCell<>() {
                @Override protected void updateItem(String v, boolean empty) {
                    super.updateItem(v, empty);
                    if (empty || v == null) { setText(null); return; }
                    setText(v);
                    setStyle(v.startsWith("✅")
                            ? "-fx-text-fill: #22c55e; -fx-font-weight: bold;"
                            : "-fx-text-fill: #d97706; -fx-font-weight: bold;");
                }
            });
        }
        orderActionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button completeBtn = new Button("Complete");
            private final Button cancelBtn   = new Button("Cancel");
            private final Button deleteBtn   = new Button("Delete");
            private final HBox   box         = new HBox(5, completeBtn, cancelBtn, deleteBtn);
            {
                box.setAlignment(Pos.CENTER);
                completeBtn.setStyle("-fx-background-color:#22c55e;-fx-text-fill:white;-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");
                cancelBtn.setStyle("-fx-background-color:#f59e0b;-fx-text-fill:white;-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");
                deleteBtn.setStyle("-fx-background-color:#ef4444;-fx-text-fill:white;-fx-font-size:11px;-fx-background-radius:5;-fx-cursor:hand;-fx-padding:5 8;");
                completeBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    if ("Completed".equals(order.getStatus())) return;
                    OrderDAO.updateOrderStatus(order.getId(), "Completed");
                    OrderDAO.deductInventoryByOrderId(order.getId());
                    List<String> lowStock = OrderDAO.getLowStockWarningsByOrderId(order.getId());
                    order.setStatus("Completed");
                    getTableView().refresh();
                    if (!lowStock.isEmpty()) {
                        StringBuilder warn = new StringBuilder("The following ingredients are running low:\n\n");
                        for (String name : lowStock) warn.append("  - ").append(name).append("\n");
                        Alert a = new Alert(Alert.AlertType.WARNING);
                        a.setTitle("Low Stock Warning");
                        a.setHeaderText("Stock alert for " + lowStock.size() + " ingredient(s)");
                        a.setContentText(warn.toString());
                        a.getDialogPane().setMinWidth(420);
                        a.show();
                    }
                });
                cancelBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    OrderDAO.updateOrderStatus(order.getId(), "Cancelled");
                    order.setStatus("Cancelled");
                    getTableView().refresh();
                });
                deleteBtn.setOnAction(e -> {
                    Order order = getTableView().getItems().get(getIndex());
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Delete Order #" + order.getId() + "?", ButtonType.YES, ButtonType.NO);
                    confirm.showAndWait().ifPresent(r -> {
                        if (r == ButtonType.YES) {
                            OrderDAO.deleteOrder(order.getId());
                            orders.remove(order);
                            details.clear();
                            selectedOrderLabel.setText("Select an order above to view its items");
                        }
                    });
                });
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                setGraphic(empty ? null : box);
            }
        });
    }

    private void setupDetailsTable() {
        detailsTable.setItems(details);
        detailsTable.setPlaceholder(new Label("Select an order to view its items."));
        detailNameCol.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().getFoodName()));
        detailQtyCol.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().getQuantity()).asObject());
        detailPriceCol.setCellValueFactory(data -> new SimpleDoubleProperty(data.getValue().getPrice()).asObject());
        detailPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
            }
        });
        detailSubtotalCol.setCellValueFactory(data -> new SimpleDoubleProperty(data.getValue().getSubtotal()).asObject());
        detailSubtotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                setText(empty || v == null ? null : String.format("₱%.2f", v));
            }
        });
    }

    private void loadAllOrders() { orders.setAll(OrderDAO.getAllOrders()); }

    private void loadOrderDetails(Order order) {
        selectedOrderLabel.setText(
                "Order #" + order.getId() + "  -  " + nullToEmpty(order.getCustomerName()) +
                        "  -  " + order.getOrderDate().format(FORMATTER) +
                        "  -  ₱" + String.format("%.2f", order.getTotalAmount()));
        details.setAll(OrderDAO.getOrderDetails(order.getId()));
    }

    @FXML private void handleRefresh() {
        loadAllOrders();
        details.clear();
        selectedOrderLabel.setText("Select an order above to view its items");
    }

    // ══════════════════════════════════════════════════════════════════════
    // RESERVATION HISTORY
    // ══════════════════════════════════════════════════════════════════════

    private void setupResHistoryTable() {
        resHistTable.setItems(resHistRows);
        resHistTable.setPlaceholder(new Label("No reservations found."));

        rhNameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name));
        rhTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().type));
        rhTypeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                setCellTextStyle(this, "Event".equalsIgnoreCase(v) ? "cell-black" : "cell-green", true);
            }
        });
        rhDateCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().date));
        rhPackageCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().packageDisplay));
        rhGuestsCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().totalGuests).asObject());
        rhAddressCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().address));
        rhContactCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().contact));
        rhPaymentCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentMethod));
        rhPaymentCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setCellTextStyle(this, "GCash".equalsIgnoreCase(v) ? "cell-blue" : "cell-green", true);
            }
        });
        rhPaymentTypeCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().paymentType));
        rhPaymentTypeCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v);
                setCellTextStyle(this, "Full".equalsIgnoreCase(v) ? "cell-green" : "cell-red", true);
            }
        });
        rhPriceCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().price).asObject());
        rhPriceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText(v <= 0 ? "—" : String.format("₱%.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
            }
        });
        rhAmountPaidCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().amountPaid).asObject());
        rhAmountPaidCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                setText(v <= 0 ? "—" : String.format("₱%.2f", v));
                setCellTextStyle(this, "cell-black", true);
            }
        });
        rhBalanceCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().balance).asObject());
        rhBalanceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); return; }
                if (v <= 0) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(String.format("₱%.2f", v));
                setCellTextStyle(this, "cell-red", true);
            }
        });
        rhStatusCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().status));
        rhStatusCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                String color = switch (v) {
                    case "Completed" -> "#22c55e";
                    case "Cancelled" -> "#ef4444";
                    case "Confirmed" -> "#4a6cf7";
                    default          -> "#f59e0b";
                };
                setStyle("-fx-text-fill: " + color + "; -fx-font-weight: bold;");
            }
        });
        rhCompletedCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().completedDate));
        rhCompletedCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v); setStyle("-fx-text-fill: #22c55e;");
            }
        });
        rhNotesCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().notes));
        rhNotesCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null || v.isBlank()) { setText("—"); setStyle("-fx-text-fill: #6b7280;"); return; }
                setText(v); setCellTextStyle(this, "cell-black", false);
            }
        });

        rhActionsCol.setCellFactory(col -> new TableCell<>() {
            private final Button viewBtn     = new Button("🍽 Items");
            private final Button completeBtn = new Button("Complete");
            private final Button cancelBtn   = new Button("Cancel");
            private final Button deleteBtn   = new Button("Delete");
            private final HBox   box         = new HBox(4, viewBtn, completeBtn, cancelBtn, deleteBtn);
            {
                box.setAlignment(Pos.CENTER);
                viewBtn.setStyle(
                        "-fx-background-color:#000000;-fx-text-fill:white;-fx-font-size:10px;" +
                                "-fx-background-radius:5;-fx-cursor:hand;-fx-padding:4 7;" +
                                "-fx-font-weight:bold;");
                completeBtn.setStyle(
                        "-fx-background-color:#22c55e;-fx-text-fill:white;-fx-font-size:10px;" +
                                "-fx-background-radius:5;-fx-cursor:hand;-fx-padding:4 7;");
                cancelBtn.setStyle(
                        "-fx-background-color:#f59e0b;-fx-text-fill:white;-fx-font-size:10px;" +
                                "-fx-background-radius:5;-fx-cursor:hand;-fx-padding:4 7;");
                deleteBtn.setStyle(
                        "-fx-background-color:#ef4444;-fx-text-fill:white;-fx-font-size:10px;" +
                                "-fx-background-radius:5;-fx-cursor:hand;-fx-padding:4 7;");

                viewBtn.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx < 0 || idx >= getTableView().getItems().size()) return;
                    ResHistoryRow row = getTableView().getItems().get(idx);
                    if ("Food".equalsIgnoreCase(row.type)) {
                        showReservationItems(row.id, row.name, row.packageDisplay, row.price);
                    } else {
                        showEventDishSelections(row.id, row.name, row.packageDisplay, row.price);
                    }
                });
                completeBtn.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx < 0 || idx >= getTableView().getItems().size()) return;
                    ResHistoryRow row = getTableView().getItems().get(idx);
                    updateReservationStatus(row.id, "Completed");
                });
                cancelBtn.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx < 0 || idx >= getTableView().getItems().size()) return;
                    ResHistoryRow row = getTableView().getItems().get(idx);
                    updateReservationStatus(row.id, "Cancelled");
                });
                deleteBtn.setOnAction(e -> {
                    int idx = getIndex();
                    if (idx < 0 || idx >= getTableView().getItems().size()) return;
                    ResHistoryRow row = getTableView().getItems().get(idx);
                    Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                            "Delete reservation for " + row.name + "?", ButtonType.YES, ButtonType.NO);
                    confirm.showAndWait().ifPresent(r -> {
                        if (r == ButtonType.YES) deleteReservation(row.id);
                    });
                });
            }
            @Override protected void updateItem(Void item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || getIndex() < 0 || getIndex() >= getTableView().getItems().size()) {
                    setGraphic(null);
                    return;
                }
                ResHistoryRow row = getTableView().getItems().get(getIndex());

                viewBtn.setVisible(true);
                viewBtn.setManaged(true);
                setGraphic(box);
            }
        });

        if (rhTypeFilter != null) {
            rhTypeFilter.getItems().addAll("All", "Event", "Food");
            rhTypeFilter.setValue("All");
        }
        if (rhStatusFilter != null) {
            rhStatusFilter.getItems().addAll("All", "Pending", "Confirmed", "Completed", "Cancelled");
            rhStatusFilter.setValue("All");
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // VIEW RESERVATION FOOD ITEMS DIALOG
    // ══════════════════════════════════════════════════════════════════════

    private void showReservationItems(int reservationId,
                                      String clientName,
                                      String packageDisplay,
                                      double reservationTotal) {

        List<ResFoodItemRow> items = new ArrayList<>();

        String sql = "SELECT food_name, quantity, price, (quantity * price) AS subtotal " +
                "FROM reservation_food_items WHERE reservation_id = ? " +
                "ORDER BY food_name ASC";

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                items.add(new ResFoodItemRow(
                        rs.getString("food_name"),
                        rs.getInt("quantity"),
                        rs.getDouble("price"),
                        rs.getDouble("subtotal")
                ));
            }
        } catch (SQLException e) {
            e.printStackTrace();
            Alert err = new Alert(Alert.AlertType.ERROR);
            err.setTitle("Error");
            err.setHeaderText(null);
            err.setContentText("Failed to load items for this reservation.\n" + e.getMessage());
            err.show();
            return;
        }

        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Food Items — " + clientName + "  (#" + reservationId + ")");
        stage.setResizable(true);
        stage.setMinWidth(560);
        stage.setMinHeight(400);

        Label titleLbl = new Label("🍽  Food Reservation Items");
        titleLbl.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        Label clientLbl = new Label("Client:  " + clientName);
        clientLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");

        Label packageLbl = new Label("Order:  " + (packageDisplay == null || packageDisplay.isBlank() || "—".equals(packageDisplay)
                ? "Custom Food Order" : packageDisplay));
        packageLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #9ca3af;");

        Label idLbl = new Label("Reservation ID:  #" + reservationId);
        idLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #4b5563;");

        VBox headerBox = new VBox(4, titleLbl, clientLbl, packageLbl, idLbl);
        headerBox.setStyle(
                "-fx-background-color: #1a1a2e; -fx-padding: 16 20; " +
                        "-fx-border-color: #2d2d4e; -fx-border-width: 0 0 1 0;");

        ObservableList<ResFoodItemRow> rows = FXCollections.observableArrayList(items);

        TableView<ResFoodItemRow> table = new TableView<>(rows);
        table.setStyle(
                "-fx-background-color: #1a1a2e; -fx-border-color: #2d2d4e; " +
                        "-fx-border-radius: 10; -fx-background-radius: 10; -fx-font-size: 13px;");
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        Label placeholder = new Label("No food items were recorded for this reservation.");
        placeholder.setStyle("-fx-text-fill: #6b7280; -fx-font-size: 13px;");
        table.setPlaceholder(placeholder);

        TableColumn<ResFoodItemRow, String> nameCol = new TableColumn<>("Item");
        nameCol.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().name));
        nameCol.setPrefWidth(220);
        nameCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(String v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(v);
                setStyle("-fx-text-fill: #e2e8f0;");
            }
        });

        TableColumn<ResFoodItemRow, Integer> qtyCol = new TableColumn<>("Qty");
        qtyCol.setCellValueFactory(d -> new SimpleIntegerProperty(d.getValue().quantity).asObject());
        qtyCol.setPrefWidth(60);
        qtyCol.setStyle("-fx-alignment: CENTER;");
        qtyCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Integer v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(String.valueOf(v));
                setStyle("-fx-text-fill: #e2e8f0; -fx-alignment: CENTER;");
            }
        });

        TableColumn<ResFoodItemRow, Double> priceCol = new TableColumn<>("Unit Price");
        priceCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().price).asObject());
        priceCol.setPrefWidth(110);
        priceCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(String.format("₱%,.2f", v));
                setStyle("-fx-text-fill: #a78bfa; -fx-alignment: CENTER-RIGHT;");
            }
        });

        TableColumn<ResFoodItemRow, Double> subtotalCol = new TableColumn<>("Subtotal");
        subtotalCol.setCellValueFactory(d -> new SimpleDoubleProperty(d.getValue().subtotal).asObject());
        subtotalCol.setPrefWidth(120);
        subtotalCol.setCellFactory(col -> new TableCell<>() {
            @Override protected void updateItem(Double v, boolean empty) {
                super.updateItem(v, empty);
                if (empty || v == null) { setText(null); setStyle(""); return; }
                setText(String.format("₱%,.2f", v));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-alignment: CENTER-RIGHT;");
            }
        });

        table.getColumns().addAll(nameCol, qtyCol, priceCol, subtotalCol);
        VBox.setVgrow(table, Priority.ALWAYS);

        double computedTotal = items.stream().mapToDouble(r -> r.subtotal).sum();
        int    totalQty      = items.stream().mapToInt(r -> r.quantity).sum();

        Label itemCountLbl = new Label(items.size() + " item" + (items.size() != 1 ? "s" : "") +
                "   ·   " + totalQty + " unit" + (totalQty != 1 ? "s" : "") + " total");
        itemCountLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #6b7280;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label computedTotalLbl = new Label("Items Total:  " + String.format("₱%,.2f", computedTotal));
        computedTotalLbl.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #22c55e;");

        HBox summaryRow = new HBox(itemCountLbl, spacer, computedTotalLbl);
        summaryRow.setAlignment(Pos.CENTER_LEFT);

        VBox summaryBox = new VBox(6, summaryRow);
        if (reservationTotal > 0 && Math.abs(reservationTotal - computedTotal) > 0.01) {
            Label resTotalLbl = new Label(
                    "Reservation Total (with fees/adjustments):  " +
                            String.format("₱%,.2f", reservationTotal));
            resTotalLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #f59e0b;");
            summaryBox.getChildren().add(resTotalLbl);
        }
        summaryBox.setStyle(
                "-fx-background-color: #1a1a2e; -fx-padding: 14 18; " +
                        "-fx-border-color: #2d2d4e; -fx-border-width: 1 0 0 0;");

        Button closeBtn = new Button("Close");
        closeBtn.setPrefWidth(120);
        closeBtn.setPrefHeight(38);
        closeBtn.setStyle(
                "-fx-background-color: #4a6cf7; -fx-text-fill: white; " +
                        "-fx-font-size: 13px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 24;");
        closeBtn.setOnAction(e -> stage.close());

        HBox btnRow = new HBox(closeBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);
        btnRow.setStyle("-fx-padding: 12 18;");

        VBox tableWrap = new VBox(table);
        tableWrap.setStyle("-fx-padding: 16 18 0 18; -fx-background-color: #0f0f1a;");
        VBox.setVgrow(tableWrap, Priority.ALWAYS);
        VBox.setVgrow(table, Priority.ALWAYS);

        VBox root = new VBox(headerBox, tableWrap, summaryBox, btnRow);
        root.setStyle("-fx-background-color: #0f0f1a;");
        VBox.setVgrow(tableWrap, Priority.ALWAYS);

        Scene scene = new Scene(root, 580, 500);
        scene.setOnKeyPressed(ev -> { if (ev.getCode() == KeyCode.ESCAPE) stage.close(); });
        stage.setScene(scene);
        stage.showAndWait();
    }

// ══════════════════════════════════════════════════════════════════════
// VIEW EVENT DISH SELECTIONS DIALOG
// ══════════════════════════════════════════════════════════════════════

    private void showEventDishSelections(int reservationId, String clientName,
                                         String packageDisplay, double reservationTotal) {

        String customOrder = null;
        String sql = "SELECT custom_order FROM Reservation WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) customOrder = rs.getString("custom_order");
        } catch (SQLException e) {
            e.printStackTrace();
            Alert err = new Alert(Alert.AlertType.ERROR);
            err.setTitle("Error");
            err.setHeaderText(null);
            err.setContentText("Failed to load dish selections for this reservation.\n" + e.getMessage());
            err.show();
            return;
        }

        Stage stage = new Stage();
        stage.initModality(Modality.APPLICATION_MODAL);
        stage.setTitle("Dish Selections — " + clientName + "  (#" + reservationId + ")");
        stage.setResizable(true);
        stage.setMinWidth(480);
        stage.setMinHeight(360);

        Label titleLbl = new Label("📦  Package Dish Selections");
        titleLbl.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        Label clientLbl = new Label("Client:  " + clientName);
        clientLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #FFFFFF;");

        Label packageLbl = new Label("Package:  " + (packageDisplay == null || packageDisplay.isBlank()
                ? "—" : packageDisplay));
        packageLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #FFFFFF");

        Label idLbl = new Label("Reservation ID:  #" + reservationId);
        idLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #FFFFFF;");

        VBox headerBox = new VBox(4, titleLbl, clientLbl, packageLbl, idLbl);
        headerBox.setStyle(
                "-fx-background-color: #000000; -fx-padding: 16 20; " +
                        "-fx-border-color: #000000; -fx-border-width: 0 0 1 0;");

        VBox listBox = new VBox(10);
        listBox.setStyle("-fx-padding: 16 18; -fx-background-color: #616161;");
        VBox.setVgrow(listBox, Priority.ALWAYS);

        if (customOrder == null || customOrder.isBlank()) {
            Label empty = new Label("No dish selections were recorded for this package\n" +
                    "(the client may not have gone through the dish picker, or this\n" +
                    "package had no defined dish requirements).");
            empty.setStyle("-fx-text-fill: #000000; -fx-font-size: 13px;");
            empty.setWrapText(true);
            listBox.getChildren().add(empty);
        } else {
            String[] lines = customOrder.split("\\n");
            boolean parsedAny = false;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) continue;
                int colonIdx = trimmed.indexOf(':');
                if (colonIdx == -1) continue;
                parsedAny = true;

                String category = trimmed.substring(0, colonIdx).trim();
                String dishesStr = trimmed.substring(colonIdx + 1).trim();

                VBox catCard = new VBox(6);
                catCard.setStyle(
                        "-fx-background-color: #F2F2F2; -fx-border-color: #000000; " +
                                "-fx-border-width: 1; -fx-border-radius: 10; -fx-background-radius: 10; " +
                                "-fx-padding: 12 14;");

                Label catLbl = new Label("📋  " + category);
                catLbl.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #000000;");
                catCard.getChildren().add(catLbl);

                if (dishesStr.isEmpty()) {
                    Label noneLbl = new Label("No dishes selected.");
                    noneLbl.setStyle("-fx-font-size: 12px; -fx-text-fill: #000000; -fx-font-style: italic;");
                    catCard.getChildren().add(noneLbl);
                } else {
                    for (String dish : dishesStr.split(",")) {
                        String d = dish.trim();
                        if (d.isEmpty()) continue;
                        Label dishLbl = new Label("•  " + d);
                        dishLbl.setStyle("-fx-font-size: 13px; -fx-text-fill: #000000; -fx-padding: 1 0 1 8;");
                        catCard.getChildren().add(dishLbl);
                    }
                }
                listBox.getChildren().add(catCard);
            }
            if (!parsedAny) {
                Label raw = new Label(customOrder);
                raw.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 12px;");
                raw.setWrapText(true);
                listBox.getChildren().add(raw);
            }
        }

        ScrollPane scroll = new ScrollPane(listBox);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background-color: #000000; -fx-background: #000000;");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        Label totalLbl = new Label("Package Total:  " + String.format("₱%,.2f", reservationTotal));
        totalLbl.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: #FFFFFF;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Button closeBtn = new Button("Close");
        closeBtn.setPrefWidth(120);
        closeBtn.setPrefHeight(38);
        closeBtn.setStyle(
                "-fx-background-color: #FF0000; -fx-text-fill: #FFFFFF; " +
                        "-fx-font-size: 13px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 24;");
        closeBtn.setOnAction(e -> stage.close());

        HBox footer = new HBox(totalLbl, spacer, closeBtn);
        footer.setAlignment(Pos.CENTER_LEFT);
        footer.setStyle(
                "-fx-background-color: #000000; -fx-padding: 14 18; " +
                        "-fx-border-color: #000000; -fx-border-width: 1 0 0 0;");

        VBox root = new VBox(headerBox, scroll, footer);
        root.setStyle("-fx-background-color: #000000;");

        Scene scene = new Scene(root, 520, 480);
        scene.setOnKeyPressed(ev -> { if (ev.getCode() == KeyCode.ESCAPE) stage.close(); });
        stage.setScene(scene);
        stage.showAndWait();
    }

    // ══════════════════════════════════════════════════════════════════════
    // RESERVATION HISTORY — DB Operations
    // ══════════════════════════════════════════════════════════════════════

    private void updateReservationStatus(int id, String status) {
        String sql = "UPDATE reservation SET status_of_order = ?" +
                (status.equals("Completed") ? ", completed_date = CURRENT_DATE" : "") +
                " WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, status);
            stmt.setInt(2, id);
            stmt.executeUpdate();
            reloadResHistWithCurrentFilters();
        } catch (SQLException e) {
            System.err.println("[updateReservationStatus] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void deleteReservation(int id) {
        String sql = "DELETE FROM reservation WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setInt(1, id);
            stmt.executeUpdate();
            reloadResHistWithCurrentFilters();
        } catch (SQLException e) {
            System.err.println("[deleteReservation] Error: " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void reloadResHistWithCurrentFilters() {
        String name         = rhSearchName  != null ? rhSearchName.getText().trim() : null;
        String date         = (rhDatePicker  != null && rhDatePicker.getValue()  != null) ? rhDatePicker.getValue().toString()  : null;
        String type         = (rhTypeFilter  != null && !"All".equals(rhTypeFilter.getValue()))   ? rhTypeFilter.getValue()   : null;
        String statusFilter = (rhStatusFilter != null && !"All".equals(rhStatusFilter.getValue())) ? rhStatusFilter.getValue() : null;
        loadResHistory(name, date, type, statusFilter);
    }

    @FXML private void handleResHistSearch() {
        String name   = rhSearchName  != null ? rhSearchName.getText().trim() : null;
        String date   = (rhDatePicker  != null && rhDatePicker.getValue()  != null) ? rhDatePicker.getValue().toString()  : null;
        String type   = (rhTypeFilter  != null && !"All".equals(rhTypeFilter.getValue()))   ? rhTypeFilter.getValue()   : null;
        String status = (rhStatusFilter != null && !"All".equals(rhStatusFilter.getValue())) ? rhStatusFilter.getValue() : null;
        loadResHistory(name, date, type, status);
    }

    @FXML private void handleResHistClear() {
        if (rhSearchName   != null) rhSearchName.clear();
        if (rhDatePicker   != null) rhDatePicker.setValue(null);
        if (rhTypeFilter   != null) rhTypeFilter.setValue("All");
        if (rhStatusFilter != null) rhStatusFilter.setValue("All");
        loadResHistory(null, null, null, null);
    }

    private void loadResHistory(String name, String date, String type, String status) {
        resHistRows.clear();
        StringBuilder sql = new StringBuilder("SELECT * FROM reservation WHERE 1=1");
        if (name   != null && !name.isEmpty())   sql.append(" AND LOWER(name_of_client) LIKE LOWER(?)");
        if (date   != null && !date.isEmpty())   sql.append(" AND CAST(SUBSTRING(date, 1, 10) AS DATE) = ?");
        if (type   != null && !type.isEmpty())   sql.append(" AND LOWER(type_of_reservation) = LOWER(?)");
        if (status != null && !status.isEmpty()) sql.append(" AND LOWER(COALESCE(status_of_order, 'Pending')) = LOWER(?)");
        sql.append(" ORDER BY id DESC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql.toString())) {
            int idx = 1;
            if (name   != null && !name.isEmpty())   stmt.setString(idx++, "%" + name + "%");
            if (date   != null && !date.isEmpty())   stmt.setString(idx++, date);
            if (type   != null && !type.isEmpty())   stmt.setString(idx++, type);
            if (status != null && !status.isEmpty()) stmt.setString(idx++, status);

            ResultSet rs = stmt.executeQuery();
            while (rs.next()) {
                ResHistoryRow row = new ResHistoryRow();
                row.id            = rs.getInt("id");
                row.name          = nullToEmpty(rs.getString("name_of_client"));
                row.contact       = nullToEmpty(rs.getString("contact_number"));
                row.type          = nullToEmpty(rs.getString("type_of_reservation"));
                row.date          = nullToEmpty(rs.getString("date"));
                row.totalGuests   = rs.getInt("total_guests");
                row.address       = nullToEmpty(rs.getString("address"));
                row.status        = nullToEmpty(rs.getString("status_of_order"));
                if (row.status.isBlank()) row.status = "Pending";
                row.price         = rs.getDouble("price");
                row.amountPaid    = rs.getDouble("amount_paid");
                row.balance       = rs.getDouble("balance");
                row.paymentMethod = nullToEmpty(rs.getString("payment_method"));
                row.paymentType   = nullToEmpty(rs.getString("payment_type"));
                row.notes         = nullToEmpty(rs.getString("notes"));
                row.completedDate = nullToEmpty(rs.getString("completed_date"));
                String pkgName = rs.getString("package_name");
                int    pkgNum  = rs.getInt("order_package");
                row.packageDisplay = (pkgName != null && !pkgName.isBlank())
                        ? pkgName : (pkgNum > 0 ? "Package " + pkgNum : "—");
                resHistRows.add(row);
            }
        } catch (SQLException e) {
            System.err.println("[loadResHistory] SQL ERROR: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // RESERVATION PACKAGES
    // ══════════════════════════════════════════════════════════════════════

    private void setupPackageManagement() { loadPackages(); }

    private void loadPackages() {
        packageListBox.getChildren().clear();
        List<PackageDAO.Package> packages = PackageDAO.getAllPackages();
        if (packages.isEmpty()) {
            Label empty = new Label("No packages found.");
            empty.setStyle("-fx-text-fill: #FFFFFF; -fx-font-size: 13px;");
            packageListBox.getChildren().add(empty);
            return;
        }
        for (PackageDAO.Package pkg : packages) {
            VBox card = new VBox(6);
            card.setStyle("-fx-background-color: #f2f2f2; -fx-border-color: black; -fx-border-width: 1;" +
                    "-fx-border-radius: 10; -fx-background-radius: 10; -fx-padding: 14 16;");
            HBox headerRow = new HBox();
            headerRow.setAlignment(Pos.CENTER_LEFT);
            Label nameLabel = new Label(pkg.packageName);
            nameLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: black;");
            HBox.setHgrow(nameLabel, Priority.ALWAYS);
            Label priceLabel = new Label("₱" + String.format("%,.2f", pkg.price));
            priceLabel.setStyle("-fx-font-size: 14px; -fx-font-weight: bold; -fx-text-fill: black;");
            VBox titlePriceBox = new VBox(2, nameLabel, priceLabel);
            HBox.setHgrow(titlePriceBox, Priority.ALWAYS);
            headerRow.getChildren().add(titlePriceBox);
            Label infoLabel = new Label("🍽 " + (pkg.dishCount == null ? "—" : pkg.dishCount) +
                    "   👥 Up to " + pkg.maxGuests + " guests");
            infoLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: black;");
            Label descLabel = new Label(pkg.description == null ? "" : pkg.description);
            descLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: black;");
            descLabel.setWrapText(true);
            HBox btnRow = new HBox(8);
            btnRow.setAlignment(Pos.CENTER_RIGHT);
            btnRow.setPadding(new Insets(6, 0, 0, 0));
            Button editBtn = new Button("Edit");
            editBtn.setStyle("-fx-background-color: #00750E; -fx-text-fill: #FFFFFF; -fx-font-size: 12px;" +
                    "-fx-font-weight: bold; -fx-background-radius: 7; -fx-border-color: #00750E;" +
                    "-fx-border-width: 1; -fx-border-radius: 7; -fx-cursor: hand; -fx-padding: 6 14;");
            editBtn.setOnAction(e -> handleEditPackage(pkg));
            Button deleteBtn = new Button("Delete");
            deleteBtn.setStyle("-fx-background-color: #A30000; -fx-text-fill: #FFFFFF; -fx-font-size: 12px;" +
                    "-fx-font-weight: bold; -fx-background-radius: 7; -fx-border-color: red;" +
                    "-fx-border-width: 1; -fx-border-radius: 7; -fx-cursor: hand; -fx-padding: 6 14;");
            deleteBtn.setOnAction(e -> handleDeletePackage(pkg));
            btnRow.getChildren().addAll(editBtn, deleteBtn);
            card.getChildren().addAll(headerRow, infoLabel, descLabel, btnRow);
            packageListBox.getChildren().add(card);
        }
    }

    @FXML private void handleAddPackage() { showPackageDialog(null); }
    private void handleEditPackage(PackageDAO.Package pkg) { showPackageDialog(pkg); }
    private void handleDeletePackage(PackageDAO.Package pkg) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Delete Package");
        confirm.setHeaderText("Delete \"" + pkg.packageName + "\"?");
        confirm.setContentText("Are you sure you want to delete this package?\nThis action cannot be undone.");
        confirm.showAndWait().ifPresent(result -> {
            if (result == ButtonType.OK) {
                boolean success = PackageDAO.deletePackage(pkg.id);
                if (success) loadPackages();
                else new Alert(Alert.AlertType.ERROR, "Failed to delete package.").show();
            }
        });
    }

    private void showPackageDialog(PackageDAO.Package existing) {
        boolean isEdit = existing != null;
        Stage dialogStage = new Stage();
        dialogStage.initModality(Modality.APPLICATION_MODAL);
        dialogStage.setTitle(isEdit ? "Edit Package" : "Add Package");
        dialogStage.setResizable(false);

        java.net.URL packagingIconUrl = getClass().getResource(
                "/com/example/orderingsystem/Zeny's & Kids Cuisine Image/Packaging.png");
        if (packagingIconUrl != null) {
            Image packagingIcon = new Image(packagingIconUrl.toExternalForm());
            dialogStage.getIcons().setAll(packagingIcon);
            dialogStage.setOnShown(event ->
                    Platform.runLater(() -> dialogStage.getIcons().setAll(packagingIcon)));
        } else {
            System.err.println("Window icon not found: Packaging.png");
        }

        // ── Shared style constants ──────────────────────────────────────────
        String fieldStyle =
                "-fx-font-size: 13px; -fx-background-color: #E7E7E7; -fx-text-fill: #000000;" +
                        "-fx-prompt-text-fill: #000000; -fx-background-radius: 8;" +
                        "-fx-border-color: #000000; -fx-border-radius: 8; -fx-padding: 8;";
        String labelStyle = "-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #000000;";
        String sectionHeaderStyle = "-fx-font-size: 13px; -fx-font-weight: bold; -fx-text-fill: #000000;";

        // ── Header ───────────────────────────────────────────────────────────
        Label title = new Label(isEdit ? "Edit Package" : "Add New Package");
        title.setStyle("-fx-font-size: 19px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");
        Label subtitle = new Label(isEdit
                ? "Update this package's details and dish requirements."
                : "Define pricing, guest limits, and what the client must choose.");
        subtitle.setStyle("-fx-font-size: 12px; -fx-text-fill: #FFFFFF;");

        // ── SECTION 1: Basic Info card ───────────────────────────────────────
        Label basicHeader = new Label(" Basic Info");
        basicHeader.setStyle(sectionHeaderStyle);

        Label nameLabel = new Label("PACKAGE NAME");
        nameLabel.setStyle(labelStyle);
        TextField nameField = new TextField(isEdit ? existing.packageName : "");
        nameField.setPromptText("e.g. Package 7...");
        nameField.setPrefHeight(38);
        nameField.setStyle(fieldStyle);

        // Price + Dish Count side-by-side
        Label priceLabel = new Label("PRICE (₱)");
        priceLabel.setStyle(labelStyle);
        String initialPriceText = "";
        if (isEdit) {
            initialPriceText = (existing.price == Math.floor(existing.price))
                    ? String.valueOf((long) existing.price)
                    : String.valueOf(existing.price);
        }
        TextField priceField = new TextField(initialPriceText);
        priceField.setPromptText("e.g. 30000");
        priceField.setPrefHeight(38);
        priceField.setStyle(fieldStyle);
        priceField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*\\.?[0-9]*")) priceField.setText(oldVal);
        });
        VBox priceBox = new VBox(4, priceLabel, priceField);
        HBox.setHgrow(priceBox, Priority.ALWAYS);

        Label dishLabel = new Label("DISH COUNT");
        dishLabel.setStyle(labelStyle);
        TextField dishField = new TextField(isEdit ? (existing.dishCount == null ? "" : existing.dishCount) : "");
        dishField.setPromptText("e.g. 14 dishes");
        dishField.setPrefHeight(38);
        dishField.setStyle(fieldStyle);
        VBox dishBox = new VBox(4, dishLabel, dishField);
        HBox.setHgrow(dishBox, Priority.ALWAYS);

        HBox priceDishRow = new HBox(12, priceBox, dishBox);

        Label guestsLabel = new Label("MAX GUESTS");
        guestsLabel.setStyle(labelStyle);
        TextField guestsField = new TextField(isEdit ? String.valueOf(existing.maxGuests) : "");
        guestsField.setPromptText("e.g. 300");
        guestsField.setPrefHeight(38);
        guestsField.setStyle(fieldStyle);
        guestsField.textProperty().addListener((obs, oldVal, newVal) -> {
            if (!newVal.matches("[0-9]*")) guestsField.setText(oldVal);
        });

        VBox basicCard = new VBox(10,
                basicHeader,
                new VBox(4, nameLabel, nameField),
                priceDishRow,
                new VBox(4, guestsLabel, guestsField));
        basicCard.setStyle(
                "-fx-background-color: #F2F2F2; -fx-border-color: #000000;" +
                        "-fx-border-width: 1; -fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 16;");

        // ── SECTION 2: Description card ─────────────────────────────────────
        Label descHeader = new Label(" Description / Inclusions");
        descHeader.setStyle(sectionHeaderStyle);
        Label descHint = new Label("Free-text summary shown to clients (e.g. perks, event duration).");
        descHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #6b7280;");
        descHint.setWrapText(true);

        TextArea descArea = new TextArea(isEdit ? (existing.description == null ? "" : existing.description) : "");
        descArea.setPromptText("e.g. Good for up to 300 guests\n- 3 Soups\n- 4 Main Dishes");
        descArea.setPrefHeight(90);
        descArea.setWrapText(true);
        descArea.setStyle(
                "-fx-font-size: 13px; -fx-control-inner-background: #F2F2F2; -fx-text-fill: #000000;" +
                        "-fx-prompt-text-fill: #000000; -fx-background-radius: 8;" +
                        "-fx-border-color: #F2F2F2; -fx-border-radius: 8; -fx-padding: 6;");

        VBox descCard = new VBox(8, descHeader, descHint, descArea);
        descCard.setStyle(
                "-fx-background-color: #F2F2F2; -fx-border-color: #000000;" +
                        "-fx-border-width: 1; -fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 16;");

        // ── SECTION 3: Dish Requirements card ───────────────────────────────
        Label reqHeader = new Label(" Dish Requirements");
        reqHeader.setStyle(sectionHeaderStyle);
        Label reqHint = new Label("Define which categories (and how many) the client must choose from.");
        reqHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #000000;");
        reqHint.setWrapText(true);

        VBox requirementRows = new VBox(8);

        List<Category> allCategories = CategoryDAO.getAllCategories();

        java.util.function.BiFunction<Integer, Integer, HBox> buildRow = (preselectedCategoryId, presetQty) -> {
            HBox row = new HBox(10);
            row.setAlignment(Pos.CENTER_LEFT);
            row.setStyle(
                    "-fx-background-color: #616161; -fx-border-color: #000000;" +
                            "-fx-border-width: 1; -fx-border-radius: 8; -fx-background-radius: 8; -fx-padding: 8 10;");

            Label catTag = new Label("Category:");
            catTag.setStyle("-fx-font-size: 11px; -fx-text-fill: #FFFFFF;");

            ComboBox<Category> catCombo = new ComboBox<>();
            catCombo.getItems().addAll(allCategories);
            catCombo.setPrefWidth(170);
            catCombo.setStyle("-fx-font-size: 12px;");
            if (preselectedCategoryId != null) {
                for (Category c : allCategories) {
                    if (c.getId() == preselectedCategoryId) { catCombo.setValue(c); break; }
                }
            }

            Label qtyTag = new Label("Qty:");
            qtyTag.setStyle("-fx-font-size: 11px; -fx-text-fill: #FFFFFF;");

            int initialQty = (presetQty == null || presetQty < 1) ? 1 : Math.min(presetQty, 50);
            SpinnerValueFactory.IntegerSpinnerValueFactory valueFactory =
                    new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 50, initialQty);
            Spinner<Integer> qtySpinner = new Spinner<>(valueFactory);
            qtySpinner.setEditable(true);
            qtySpinner.setPrefWidth(76);
            qtySpinner.getEditor().setTextFormatter(new TextFormatter<String>(change ->
                    change.getControlNewText().matches("[0-9]{0,2}") ? change : null));
            qtySpinner.focusedProperty().addListener((obs, wasFocused, isNowFocused) -> {
                if (!isNowFocused) {
                    commitPackageQtySpinner(qtySpinner);
                }
            });
            qtySpinner.getEditor().setOnAction(ev -> commitPackageQtySpinner(qtySpinner));

            Region rowSpacer = new Region();
            HBox.setHgrow(rowSpacer, Priority.ALWAYS);

            Button removeBtn = new Button("✕");
            removeBtn.setStyle(
                    "-fx-background-color: transparent; -fx-text-fill: #ef4444; -fx-font-size: 13px;" +
                            "-fx-font-weight: bold; -fx-cursor: hand; -fx-padding: 2 8;");

            row.getChildren().addAll(catTag, catCombo, qtyTag, qtySpinner, rowSpacer, removeBtn);
            removeBtn.setOnAction(e -> requirementRows.getChildren().remove(row));
            return row;
        };

        if (isEdit) {
            List<PackageRequirementDAO.Requirement> existingReqs =
                    PackageRequirementDAO.getRequirementsForPackage(existing.id);
            for (PackageRequirementDAO.Requirement r : existingReqs) {
                requirementRows.getChildren().add(buildRow.apply(r.categoryId, r.quantityRequired));
            }
        }

        Label noRequirementsHint = new Label("No requirements yet — add one below if this package needs specific dish selections.");
        noRequirementsHint.setStyle("-fx-font-size: 11px; -fx-text-fill: #4b5563; -fx-font-style: italic;");
        noRequirementsHint.setWrapText(true);
        noRequirementsHint.setVisible(requirementRows.getChildren().isEmpty());
        noRequirementsHint.setManaged(requirementRows.getChildren().isEmpty());
        requirementRows.getChildren().addListener((javafx.collections.ListChangeListener<javafx.scene.Node>) c -> {
            boolean empty = requirementRows.getChildren().isEmpty();
            noRequirementsHint.setVisible(empty);
            noRequirementsHint.setManaged(empty);
        });

        Button addRowBtn = new Button("+ Add Requirement");
        addRowBtn.setMaxWidth(Double.MAX_VALUE);
        addRowBtn.setStyle(
                "-fx-background-color: #B8FFC0; -fx-text-fill: #004708; -fx-font-size: 12px;" +
                        "-fx-font-weight: bold; -fx-background-radius: 8; -fx-border-color: #00D118;" +
                        "-fx-border-width: 1; -fx-border-radius: 8; -fx-cursor: hand; -fx-padding: 8 14;");
        addRowBtn.setOnAction(e -> requirementRows.getChildren().add(buildRow.apply(null, 1)));

        VBox reqCard = new VBox(10, reqHeader, reqHint, noRequirementsHint, requirementRows, addRowBtn);
        reqCard.setStyle(
                "-fx-background-color: #f2f2f2; -fx-border-color: #000000;" +
                        "-fx-border-width: 1; -fx-border-radius: 12; -fx-background-radius: 12; -fx-padding: 16;");

        // ── Error + footer buttons ───────────────────────────────────────────
        Label errorLabel = new Label("");
        errorLabel.setStyle("-fx-font-size: 12px; -fx-text-fill: #ef4444; -fx-font-weight: bold;");
        errorLabel.setWrapText(true);

        Button confirmBtn = new Button(isEdit ? "Save Changes" : "Add Package");
        confirmBtn.setPrefHeight(42);
        confirmBtn.setPrefWidth(150);
        confirmBtn.setStyle(
                "-fx-background-color: #0F7401; -fx-text-fill: #FFFFFF; -fx-font-size: 13px;" +
                        "-fx-font-weight: bold; -fx-background-radius: 8; -fx-cursor: hand;");

        Button cancelBtn = new Button("Cancel");
        cancelBtn.setPrefHeight(42);
        cancelBtn.setPrefWidth(110);
        cancelBtn.setStyle(
                "-fx-background-color: #CF0202; -fx-text-fill: #FFFFFF; -fx-font-size: 13px;" +
                        "-fx-background-radius: 8; -fx-border-color: #3d3d5e; -fx-border-width: 1;" +
                        "-fx-border-radius: 8; -fx-cursor: hand;");
        cancelBtn.setOnAction(e -> dialogStage.close());

        confirmBtn.setOnAction(e -> {
            String pkgName  = nameField.getText().trim();
            String priceStr = priceField.getText().trim();
            String dish     = dishField.getText().trim();
            String guestStr = guestsField.getText().trim();
            String desc     = descArea.getText().trim();

            if (pkgName.isEmpty())  { errorLabel.setText("Package name is required."); return; }
            if (priceStr.isEmpty()) { errorLabel.setText("Price is required."); return; }
            if (guestStr.isEmpty()) { errorLabel.setText("Max guests is required."); return; }

            double price; int maxGuests;
            try { price = Double.parseDouble(priceStr); } catch (NumberFormatException ex) { errorLabel.setText("Please enter a valid price."); return; }
            try { maxGuests = Integer.parseInt(guestStr); } catch (NumberFormatException ex) { errorLabel.setText("Please enter a valid guest count."); return; }

            List<int[]> requirementPairs = new ArrayList<>();
            Set<Integer> seenCategoryIds = new HashSet<>();
            for (javafx.scene.Node node : requirementRows.getChildren()) {
                HBox row = (HBox) node;
                ComboBox<Category> catCombo = (ComboBox<Category>) row.getChildren().get(1);
                Spinner<Integer> qtySpinner = (Spinner<Integer>) row.getChildren().get(3);
                Category selectedCat = catCombo.getValue();
                if (selectedCat == null) {
                    errorLabel.setText("Please select a category for every requirement row (or remove it).");
                    return;
                }
                if (!seenCategoryIds.add(selectedCat.getId())) {
                    errorLabel.setText("Duplicate category \"" + selectedCat.getName() + "\" in dish requirements.");
                    return;
                }
                Integer parsedQty = parsePackageRequirementQty(qtySpinner.getEditor().getText(), 1, 50);
                if (parsedQty == null) {
                    errorLabel.setText("Please enter a valid quantity (1–50) for \"" + selectedCat.getName() + "\".");
                    return;
                }
                qtySpinner.getValueFactory().setValue(parsedQty);
                requirementPairs.add(new int[]{ selectedCat.getId(), parsedQty });
            }

            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle(isEdit ? "Save Changes" : "Add Package");
            confirm.setHeaderText(null);
            confirm.setContentText(isEdit ? "Save changes to \"" + pkgName + "\"?" : "Add \"" + pkgName + "\" as a new package?");
            confirm.showAndWait().ifPresent(result -> {
                if (result == ButtonType.OK) {
                    boolean success;
                    int packageId;
                    if (isEdit) {
                        success = PackageDAO.updatePackage(existing.id, pkgName, price, dish, desc, maxGuests);
                        packageId = existing.id;
                    } else {
                        success = PackageDAO.addPackage(pkgName, price, dish, desc, maxGuests);
                        packageId = success ? findLatestPackageIdByName(pkgName) : -1;
                    }

                    if (success && packageId > 0) {
                        boolean reqSaved = PackageRequirementDAO.replaceRequirementsForPackage(packageId, requirementPairs);
                        if (!reqSaved) {
                            errorLabel.setText("Package saved, but failed to save dish requirements. Please try again.");
                            return;
                        }
                        AppCache.getInstance().refreshReservationPackages();
                        dialogStage.close();
                        loadPackages();
                    } else {
                        errorLabel.setText("Database error. Please try again.");
                    }
                }
            });
        });

        HBox btnRow = new HBox(10, cancelBtn, confirmBtn);
        btnRow.setAlignment(Pos.CENTER_RIGHT);

        VBox layout = new VBox(16,
                new VBox(4, title, subtitle),
                basicCard,
                descCard,
                reqCard,
                errorLabel,
                btnRow);
        layout.setStyle("-fx-padding: 26; -fx-background-color: #000000");

        ScrollPane scrollWrap = new ScrollPane(layout);
        scrollWrap.setFitToWidth(true);
        scrollWrap.setStyle("-fx-background: #000000; -fx-background-color: #000000;");

        Scene dialogScene = new Scene(scrollWrap, 560, 760);
        dialogScene.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) dialogStage.close(); });
        dialogStage.setScene(dialogScene);
        dialogStage.showAndWait();
    }

    private static void commitPackageQtySpinner(Spinner<Integer> qtySpinner) {
        if (qtySpinner == null || qtySpinner.getValueFactory() == null) return;
        Integer parsed = parsePackageRequirementQty(qtySpinner.getEditor().getText(), 1, 50);
        if (parsed != null) {
            qtySpinner.getValueFactory().setValue(parsed);
        } else {
            Integer current = qtySpinner.getValue();
            qtySpinner.getEditor().setText(String.valueOf(current == null ? 1 : current));
        }
    }

    public static Integer parsePackageRequirementQty(String rawText, int min, int max) {
        if (rawText == null) return null;
        String trimmed = rawText.trim();
        if (trimmed.isEmpty()) return null;
        try {
            int val = Integer.parseInt(trimmed);
            return (val >= min && val <= max) ? val : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int findLatestPackageIdByName(String packageName) {
        List<PackageDAO.Package> all = PackageDAO.getAllPackages();
        int bestId = -1;
        for (PackageDAO.Package p : all) {
            if (p.packageName.equals(packageName) && p.id > bestId) bestId = p.id;
        }
        return bestId;
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Table Column Setup
    // ══════════════════════════════════════════════════════════════════════

    private void setupSalesReportTableColumns() {
        colOrderDate.setCellValueFactory(d -> d.getValue().dateProperty());
        colOrderCount.setCellValueFactory(d -> d.getValue().orderCountProperty().asObject());
        colOrderRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colOrderRevenue.setCellFactory(col -> currencyCell());
        if (colOrderRegularCount != null)
            colOrderRegularCount.setCellValueFactory(d -> d.getValue().regularOrderCountProperty().asObject());
        if (colOrderFoodResCount != null)
            colOrderFoodResCount.setCellValueFactory(d -> d.getValue().foodResCountProperty().asObject());
        orderSalesTable.setItems(orderSalesList);

        colResPackage.setCellValueFactory(d -> d.getValue().packageNameProperty());
        colResBookings.setCellValueFactory(d -> d.getValue().bookingsProperty().asObject());
        colResRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colResRevenue.setCellFactory(col -> currencyCell());
        resSalesTable.setItems(resSalesList);

        colCombinedSource.setCellValueFactory(d -> d.getValue().sourceProperty());
        colCombinedRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colCombinedRevenue.setCellFactory(col -> currencyCell());
        combinedTable.setItems(combinedList);

        colProductName.setCellValueFactory(d -> d.getValue().foodNameProperty());
        colProductQty.setCellValueFactory(d -> d.getValue().quantitySoldProperty().asObject());
        colProductRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colProductRevenue.setCellFactory(col -> currencyCell());
        productTable.setItems(productList);

        colPaymentMethod.setCellValueFactory(d -> d.getValue().paymentMethodProperty());
        colPaymentRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colPaymentRevenue.setCellFactory(col -> currencyCell());
        colPaymentCount.setCellValueFactory(d -> d.getValue().countProperty().asObject());
        paymentTable.setItems(paymentList);

        colIngredient.setCellValueFactory(d -> d.getValue().ingredientProperty());
        colIngQty.setCellValueFactory(d -> d.getValue().usedQuantityProperty().asObject());
        colIngQty.setCellFactory(col -> decimalCell());
        colIngUnit.setCellValueFactory(d -> d.getValue().unitProperty());
        colIngCost.setCellValueFactory(d -> d.getValue().costProperty().asObject());
        colIngCost.setCellFactory(col -> currencyCell());
        ingredientTable.setItems(ingredientList);

        colPackagingItem.setCellValueFactory(d -> d.getValue().packagingItemProperty());
        colPkgQty.setCellValueFactory(d -> d.getValue().usedQuantityProperty().asObject());
        colPkgQty.setCellFactory(col -> decimalCell());
        colPkgUnit.setCellValueFactory(d -> d.getValue().unitProperty());
        colPkgCost.setCellValueFactory(d -> d.getValue().costProperty().asObject());
        colPkgCost.setCellFactory(col -> currencyCell());
        packagingTable.setItems(packagingList);

        colResStatus.setCellValueFactory(d -> d.getValue().statusProperty());
        colResStatus.setCellFactory(col -> statusBadgeCell());
        colResStatusCount.setCellValueFactory(d -> d.getValue().countProperty().asObject());
        resStatusTable.setItems(resStatusList);

        if (foodResStatusTable != null && colFoodResStatus != null && colFoodResStatusCount != null) {
            colFoodResStatus.setCellValueFactory(d -> d.getValue().statusProperty());
            colFoodResStatus.setCellFactory(col -> statusBadgeCell());
            colFoodResStatusCount.setCellValueFactory(d -> d.getValue().countProperty().asObject());
            foodResStatusTable.setItems(foodResStatusList);
        }
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Date Filter
    // ══════════════════════════════════════════════════════════════════════

    private void setupSalesDateFilter() {
        if (customDateBox != null) { customDateBox.setVisible(false); customDateBox.setManaged(false); }
        if (startDatePicker != null) startDatePicker.setValue(LocalDate.now().minusMonths(1));
        if (endDatePicker   != null) endDatePicker.setValue(LocalDate.now());
        if (dateToggleGroup != null) {
            dateToggleGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
                if (newT == null) return;
                if (customDateBox != null) {
                    boolean isCustom = newT == btnCustom;
                    customDateBox.setVisible(isCustom);
                    customDateBox.setManaged(isCustom);
                }
                if      (newT == btnToday)     applyDateRange(SalesReportModel.DateRangeType.TODAY);
                else if (newT == btnThisWeek)  applyDateRange(SalesReportModel.DateRangeType.THIS_WEEK);
                else if (newT == btnThisMonth) applyDateRange(SalesReportModel.DateRangeType.THIS_MONTH);
            });
        }
    }

    private void applyDateRange(SalesReportModel.DateRangeType type) {
        LocalDate today = LocalDate.now();
        switch (type) {
            case TODAY      -> { currentStartDate = today; currentEndDate = today; }
            case THIS_WEEK  -> { currentStartDate = today.with(DayOfWeek.MONDAY); currentEndDate = today; }
            case THIS_MONTH -> { currentStartDate = today.withDayOfMonth(1); currentEndDate = today; }
            case CUSTOM -> {
                if (startDatePicker != null && startDatePicker.getValue() != null)
                    currentStartDate = startDatePicker.getValue();
                if (endDatePicker   != null && endDatePicker.getValue()   != null)
                    currentEndDate   = endDatePicker.getValue();
            }
        }
        updateRangeLabel();
        loadAllSalesData();
    }

    @FXML private void handleApplyCustomRange() { applyDateRange(SalesReportModel.DateRangeType.CUSTOM); }
    @FXML private void handleSalesRefresh()     { loadAllSalesData(); }

    private void updateRangeLabel() {
        if (lblCurrentRange != null)
            lblCurrentRange.setText(currentStartDate.format(DISPLAY_FMT) + "  →  " + currentEndDate.format(DISPLAY_FMT));
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Auto-Refresh
    // ══════════════════════════════════════════════════════════════════════

    private void setupSalesAutoRefresh() {
        if (autoRefreshTimeline != null) return;
        autoRefreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(30), e -> {
                    if (!refreshPaused) loadAllSalesData();
                })
        );
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    private void setupToggleRefreshButton() {
        if (btnToggleRefresh == null) return;
        btnToggleRefresh.setSelected(false);
        btnToggleRefresh.setText("⏸  Stop Refresh");
        btnToggleRefresh.setStyle(refreshRunningStyle());
        btnToggleRefresh.selectedProperty().addListener((obs, wasSelected, isSelected) -> {
            if (isSelected) {
                refreshPaused = true;
                btnToggleRefresh.setText("▶  Resume Refresh");
                btnToggleRefresh.setStyle(refreshPausedStyle());
            } else {
                refreshPaused = false;
                btnToggleRefresh.setText("⏸  Stop Refresh");
                btnToggleRefresh.setStyle(refreshRunningStyle());
                loadAllSalesData();
            }
        });
    }

    private String refreshRunningStyle() {
        return "-fx-background-color: #374151; -fx-text-fill: #9ca3af;" +
                "-fx-font-size: 12px; -fx-font-weight: bold;" +
                "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;" +
                "-fx-border-color: #4b5563; -fx-border-width: 1; -fx-border-radius: 8;";
    }

    private String refreshPausedStyle() {
        return "-fx-background-color: #7c3aed; -fx-text-fill: white;" +
                "-fx-font-size: 12px; -fx-font-weight: bold;" +
                "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 8 16;";
    }

    public void stopSalesAutoRefresh() {
        if (autoRefreshTimeline != null) autoRefreshTimeline.stop();
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Data Loading
    // ══════════════════════════════════════════════════════════════════════

    private void loadAllSalesData() {
        showSalesLoading(true, "Loading reports...");
        salesService.loadAllReports(
                currentStartDate, currentEndDate,
                data -> {
                    applyDashboard(data.summary);
                    applyOrderSales(data.orderSales);
                    applyResSales(data.reservationSales);
                    applyCombinedRevenue(data.combinedRevenue);
                    applyProducts(data.productPerformance);
                    applyPayments(data.paymentMethods);
                    applyIngredients(data.ingredientCosts);
                    applyPackagingSales(data.packagingCosts);
                    applyGrossProfit(data.grossProfit);
                    applyResStatus(data.reservationStatus);
                    applyFoodResStatus(data.foodReservationStatus);
                    updateCharts(data);

                    cachedSummary       = data.summary;
                    cachedOrders        = data.orderSales;
                    cachedResSales      = data.reservationSales;
                    cachedProducts      = data.productPerformance;
                    cachedIngredients   = data.ingredientCosts;
                    cachedPackaging     = data.packagingCosts;
                    cachedPayments      = data.paymentMethods;
                    cachedGrossProfit   = data.grossProfit;
                    cachedResStatus     = data.reservationStatus;
                    cachedFoodResStatus = data.foodReservationStatus;
                    cachedMonthlyTrend  = data.monthlyTrend;

                    showSalesLoading(false, "");
                    updateLastRefreshTime();
                },
                ex -> {
                    showSalesLoading(false, "");
                    showSalesError("Failed to load report data: " + ex.getMessage());
                    ex.printStackTrace();
                }
        );
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Apply Data to UI
    // ══════════════════════════════════════════════════════════════════════

    private void applyDashboard(SalesReportModel.DashboardSummary s) {
        if (s == null) return;
        setLabel(kpiSalesToday,  fmtCurrency(s.getTotalSalesToday()));
        setLabel(kpiSalesWeek,   fmtCurrency(s.getTotalSalesWeek()));
        setLabel(kpiSalesMonth,  fmtCurrency(s.getTotalSalesMonth()));
        setLabel(kpiTotalOrders,       String.valueOf(s.getTotalOrders()));
        setLabel(kpiTotalReservations, String.valueOf(s.getTotalReservations()));
        setLabel(kpiAvgOrder,          fmtCurrency(s.getAverageOrderValue()));
        setLabel(kpiCompleted, String.valueOf(s.getAllTimeCompletedTotal()));
        setLabel(kpiPending,   String.valueOf(s.getAllTimePendingTotal()));
        setLabel(kpiCancelled, String.valueOf(s.getAllTimeCancelledTotal()));
        setLabel(kpiFoodRevenue,  fmtCurrency(s.getFoodRevenue()));
        setLabel(kpiResRevenue,   fmtCurrency(s.getReservationRevenue()));
        setLabel(kpiTotalRevenue, fmtCurrency(s.getTotalRevenue()));

        int regCompleted  = s.getRawOrderCompleted();
        int regPending    = s.getRawOrderPending();
        int regCancelled  = s.getRawOrderCancelled();
        int regTotal      = s.getPeriodRegularOrderTotal();
        double regRevenue = s.getOrderRevenue();
        double regAvg     = regCompleted > 0 ? regRevenue / regCompleted : 0.0;

        setLabel(kpiRegularOrderCount,     String.valueOf(regTotal));
        setLabel(kpiRegularOrderRevenue,   fmtCurrency(regRevenue));
        setLabel(kpiRegularOrderPending,   String.valueOf(regPending));
        setLabel(kpiRegularOrderCompleted, String.valueOf(regCompleted));
        setLabel(kpiRegularOrderCancelled, String.valueOf(regCancelled));
        setLabel(kpiRegularOrderAvg,       fmtCurrency(regAvg));

        int foodTotal      = s.getPeriodFoodResTotal();
        double foodRevenue = s.getFoodReservationRevenue();
        double foodAvg     = s.getCompletedFoodReservations() > 0
                ? foodRevenue / s.getCompletedFoodReservations() : 0.0;

        setLabel(kpiFoodResCount,     String.valueOf(foodTotal));
        setLabel(kpiFoodResPending,   String.valueOf(s.getPendingFoodReservations()));
        setLabel(kpiFoodResCompleted, String.valueOf(s.getCompletedFoodReservations()));
        setLabel(kpiFoodResCancelled, String.valueOf(s.getCancelledFoodReservations()));
        setLabel(kpiFoodResRevenue,   fmtCurrency(foodRevenue));
        setLabel(kpiFoodResAvg,       fmtCurrency(foodAvg));

        int eventTotal      = s.getPeriodEventResTotal();
        double eventRevenue = s.getReservationRevenue();
        double eventAvg     = s.getCompletedReservations() > 0
                ? eventRevenue / s.getCompletedReservations() : 0.0;

        setLabel(kpiEventResCount,     String.valueOf(eventTotal));
        setLabel(kpiEventResPending,   String.valueOf(s.getPendingReservations()));
        setLabel(kpiEventResCompleted, String.valueOf(s.getCompletedReservations()));
        setLabel(kpiEventResCancelled, String.valueOf(s.getCancelledReservations()));
        setLabel(kpiEventResRevenue,   fmtCurrency(eventRevenue));
        setLabel(kpiEventResAvg,       fmtCurrency(eventAvg));
    }

    private void applyOrderSales(List<SalesReportModel.OrderSalesRow> rows) {
        orderSalesList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.OrderSalesRow::getRevenue).sum();
        int    count = rows.stream().mapToInt(SalesReportModel.OrderSalesRow::getOrderCount).sum();
        setLabel(lblOrderTotalRevenue, fmtCurrency(total));
        setLabel(lblOrderTotalCount,   String.valueOf(count));
        setLabel(lblOrderAvg,          fmtCurrency(count > 0 ? total / count : 0));
    }

    private void applyResSales(List<SalesReportModel.ReservationSalesRow> rows) {
        resSalesList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.ReservationSalesRow::getRevenue).sum();
        int    count = rows.stream().mapToInt(SalesReportModel.ReservationSalesRow::getBookings).sum();
        setLabel(lblResTotalRevenue, fmtCurrency(total));
        setLabel(lblResEvents,       String.valueOf(count));
        setLabel(lblResAvg,          fmtCurrency(count > 0 ? total / count : 0));
    }

    private void applyCombinedRevenue(List<SalesReportModel.CombinedRevenueRow> rows) { combinedList.setAll(rows); }
    private void applyProducts(List<SalesReportModel.ProductPerformanceRow> rows)      { productList.setAll(rows); }
    private void applyPayments(List<SalesReportModel.PaymentMethodRow> rows)           { paymentList.setAll(rows); }

    private void applyIngredients(List<SalesReportModel.IngredientCostRow> rows) {
        ingredientList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.IngredientCostRow::getCost).sum();
        setLabel(lblIngTotalCost, "Total Ingredient Cost: " + fmtCurrency(total));
    }

    private void applyPackagingSales(List<SalesReportModel.PackagingCostRow> rows) {
        packagingList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.PackagingCostRow::getCost).sum();
        setLabel(lblPkgTotalCost, "Total Packaging Cost: " + fmtCurrency(total));
    }

    // ══════════════════════════════════════════════════════════════════════
    // ★ UPDATED applyGrossProfit — shows food revenue and event revenue
    //   separately; gross profit is calculated only from food-bearing revenue
    //   so the margin reflects the true profitability of food operations.
    //   Event reservation revenue is shown as a separate "bonus" income line.
    // ══════════════════════════════════════════════════════════════════════
    private void applyGrossProfit(SalesReportModel.GrossProfit gp) {
        if (gp == null) return;

        // Food-bearing revenue (Orders + Food Reservations)
        setLabel(gpFoodRevenue, fmtCurrency(gp.getFoodRevenue()));

        // Event Reservation revenue (separate — no ingredient/packaging cost)
        setLabel(gpEventRevenue, fmtCurrency(gp.getEventReservationRevenue()));

        // Total combined income
        setLabel(gpTotalIncome, fmtCurrency(gp.getTotalIncomeWithEvents()));

        // Costs
        setLabel(gpIngCost, fmtCurrency(gp.getIngredientCost()));
        setLabel(gpPkgCost, fmtCurrency(gp.getPackagingCost()));

        // Gross profit (food revenue - costs only; event revenue excluded)
        setLabel(gpProfit, fmtCurrency(gp.getGrossProfit()));

        // Margin %
        setLabel(gpMargin, String.format("%.1f%%", gp.getGrossMarginPercent()));

        if (gpMarginBar != null) {
            double progress = Math.min(1.0, Math.max(0.0, gp.getGrossMarginPercent() / 100.0));
            gpMarginBar.setProgress(progress);
            String color = progress >= 0.5 ? "#22c55e" : progress >= 0.3 ? "#f59e0b" : "#ef4444";
            gpMarginBar.setStyle("-fx-accent: " + color + ";");
        }

        if (gpProfit != null) {
            gpProfit.setStyle(gp.getGrossProfit() >= 0
                    ? "-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-font-size: 24px;"
                    : "-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-font-size: 24px;");
        }
    }

    private void applyResStatus(List<SalesReportModel.ReservationStatusRow> rows)     { resStatusList.setAll(rows); }
    private void applyFoodResStatus(List<SalesReportModel.ReservationStatusRow> rows) {
        if (rows != null) foodResStatusList.setAll(rows);
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Charts
    // ══════════════════════════════════════════════════════════════════════

    private void updateCharts(SalesReportService.AllReportData data) {
        updateRevenueLineChart(data.monthlyTrend);
        updateBestSellerBarChart(data.productPerformance);
        // Custom pie charts — completely redrawn each time, no stale CSS nodes
        drawCustomPieChart(paymentPiePane,       buildPaymentSlices(data.paymentMethods),    "Payment Method Distribution");
        drawCustomPieChart(revenueSourcePiePane, buildRevenueSourceSlices(data.summary),      "Revenue Source");
        drawCustomPieChart(resStatusPiePane,     buildResStatusSlices(data.reservationStatus),"Event Reservation Status");
    }

    // ── Pie data holder ───────────────────────────────────────────────────

    private static class PieSlice {
        final String label;
        final double value;
        final Color  color;
        PieSlice(String label, double value, Color color) {
            this.label = label; this.value = value; this.color = color;
        }
    }

    // ── Slice builders ────────────────────────────────────────────────────

    private List<PieSlice> buildPaymentSlices(List<SalesReportModel.PaymentMethodRow> rows) {
        List<PieSlice> slices = new ArrayList<>();
        if (rows == null) return slices;
        double total = rows.stream().mapToDouble(SalesReportModel.PaymentMethodRow::getRevenue).sum();
        for (int i = 0; i < rows.size(); i++) {
            SalesReportModel.PaymentMethodRow r = rows.get(i);
            if (r.getRevenue() <= 0) continue;
            double pct = total > 0 ? (r.getRevenue() / total) * 100.0 : 0;
            slices.add(new PieSlice(
                    r.getPaymentMethod() + " (" + String.format("%.0f%%", pct) + ")",
                    r.getRevenue(),
                    "GCash".equalsIgnoreCase(r.getPaymentMethod())
                            ? Color.web("#3b82f6")
                            : "Cash".equalsIgnoreCase(r.getPaymentMethod())
                              ? Color.web("#22c55e")
                              : PAYMENT_COLORS[i % PAYMENT_COLORS.length]));
        }
        return slices;
    }

    private List<PieSlice> buildRevenueSourceSlices(SalesReportModel.DashboardSummary s) {
        List<PieSlice> slices = new ArrayList<>();
        if (s == null) return slices;
        double total = s.getOrderRevenue() + s.getFoodReservationRevenue() + s.getReservationRevenue();
        String[] labels = {"Regular Orders", "Food Reservations", "Event Reservations"};
        double[] values = {s.getOrderRevenue(), s.getFoodReservationRevenue(), s.getReservationRevenue()};
        for (int i = 0; i < 3; i++) {
            if (values[i] <= 0) continue;
            double pct = total > 0 ? (values[i] / total) * 100.0 : 0;
            slices.add(new PieSlice(
                    labels[i] + " (" + String.format("%.0f%%", pct) + ")",
                    values[i],
                    REVENUE_SOURCE_COLORS[i % REVENUE_SOURCE_COLORS.length]));
        }
        return slices;
    }

    private List<PieSlice> buildResStatusSlices(List<SalesReportModel.ReservationStatusRow> rows) {
        List<PieSlice> slices = new ArrayList<>();
        if (rows == null) return slices;
        int total = rows.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        for (SalesReportModel.ReservationStatusRow r : rows) {
            if (r.getCount() <= 0) continue;
            double pct = total > 0 ? (r.getCount() * 100.0) / total : 0;
            slices.add(new PieSlice(
                    r.getStatus() + " (" + String.format("%.0f%%", pct) + ")",
                    r.getCount(),
                    Color.web(getStatusColor(r.getStatus()))));
        }
        return slices;
    }

    // ══════════════════════════════════════════════════════════════════════
    // ★ CORE FIX — drawCustomPieChart
    //
    // Replaces JavaFX PieChart entirely. JavaFX PieChart accumulates stale
    // CSS label Text nodes in the scene graph on every setData() call; those
    // ghost nodes overlap and produce the "messy text" on refresh.
    //
    // This method clears the Pane and redraws everything from scratch using
    // Arc shapes and Label nodes each time — zero CSS accumulation, zero
    // stale nodes, perfectly clean on every refresh cycle.
    //
    // Layout: donut ring on the left half, stacked legend on the right half.
    // ══════════════════════════════════════════════════════════════════════
    private void drawCustomPieChart(Pane pane, List<PieSlice> slices, String title) {
        if (pane == null) return;

        // ── Wipe everything — this is the critical fix ─────────────────────
        pane.getChildren().clear();

        double paneW = pane.getPrefWidth()  > 0 ? pane.getPrefWidth()  : 340;
        double paneH = pane.getPrefHeight() > 0 ? pane.getPrefHeight() : 260;

        // ── Title ──────────────────────────────────────────────────────────
        Label titleLbl = new Label(title);
        titleLbl.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: black;");
        titleLbl.setLayoutX(8);
        titleLbl.setLayoutY(6);
        pane.getChildren().add(titleLbl);

        if (slices.isEmpty()) {
            Label emptyLbl = new Label("No data for selected period");
            emptyLbl.setStyle("-fx-font-size: 11px; -fx-text-fill: #4b5563;");
            emptyLbl.setLayoutX(paneW / 2 - 80);
            emptyLbl.setLayoutY(paneH / 2 - 8);
            pane.getChildren().add(emptyLbl);
            return;
        }

        // ── Donut geometry ─────────────────────────────────────────────────
        double chartAreaH = paneH - 28;   // leave room for title
        double outerR     = Math.min(paneW * 0.38, chartAreaH / 2) - 6;
        double innerR     = outerR * 0.52; // donut hole ratio
        double cx         = paneW * 0.38;  // center x (left portion)
        double cy         = 28 + chartAreaH / 2.0;

        double total = slices.stream().mapToDouble(s -> s.value).sum();
        double startAngle = 90.0; // start from top

        for (PieSlice slice : slices) {
            double sweep = total > 0 ? -(slice.value / total) * 360.0 : 0;

            // Outer arc (filled sector)
            Arc arc = new Arc(cx, cy, outerR, outerR, startAngle, sweep);
            arc.setType(ArcType.ROUND);
            arc.setFill(slice.color);
            arc.setStroke(Color.TRANSPARENT);
            arc.setStrokeWidth(0);
            pane.getChildren().add(arc);

            // Inner circle punches the donut hole — drawn per slice as white
            // overlay; final solid circle added after loop
            startAngle += sweep;
        }

        // ── Donut hole (solid background circle) ──────────────────────────
        Circle hole = new Circle(cx, cy, innerR);
        hole.setFill(Color.web("#f2f2f2"));
        hole.setStroke(Color.TRANSPARENT);
        pane.getChildren().add(hole);

        // ── Center label (total count / value) ───────────────────────────
        int sliceCount = slices.size();
        Label cntLbl = new Label(sliceCount + (sliceCount == 1 ? " type" : " types"));
        cntLbl.setStyle("-fx-font-size: 10px; -fx-text-fill: black;");
        // Position is approximate — use layout after render if needed
        cntLbl.setLayoutX(cx - 22);
        cntLbl.setLayoutY(cy - 8);
        pane.getChildren().add(cntLbl);

        // ── Legend (right side) ───────────────────────────────────────────
        double legendX    = paneW * 0.68;
        double legendY    = 30;
        double rowHeight  = Math.min(22.0, (paneH - 36) / Math.max(slices.size(), 1));

        for (int i = 0; i < slices.size(); i++) {
            PieSlice slice = slices.get(i);
            double y = legendY + i * rowHeight;

            // Color swatch
            javafx.scene.shape.Rectangle swatch = new javafx.scene.shape.Rectangle(10, 10);
            swatch.setFill(slice.color);
            swatch.setArcWidth(3);
            swatch.setArcHeight(3);
            swatch.setLayoutX(legendX);
            swatch.setLayoutY(y + (rowHeight - 10) / 2.0);

            // Label
            Label lbl = new Label(slice.label);
            lbl.setStyle("-fx-font-size: 10px; -fx-text-fill: black;");
            lbl.setLayoutX(legendX + 14);
            lbl.setLayoutY(y + (rowHeight - 14) / 2.0);
            lbl.setPrefWidth(paneW - legendX - 18);
            lbl.setWrapText(false);

            pane.getChildren().addAll(swatch, lbl);
        }
    }

    // ── Line chart (unchanged logic, styling preserved) ───────────────────

    private void updateRevenueLineChart(List<SalesReportModel.MonthlyTrendRow> rows) {
        if (revenueLineChart == null || rows == null) return;
        revenueLineChart.getData().clear();

        XYChart.Series<String, Number> ordersSeries   = new XYChart.Series<>(); ordersSeries.setName("Regular Orders");
        XYChart.Series<String, Number> foodResSeries  = new XYChart.Series<>(); foodResSeries.setName("Food Reservations");
        XYChart.Series<String, Number> eventResSeries = new XYChart.Series<>(); eventResSeries.setName("Event Reservations");

        for (SalesReportModel.MonthlyTrendRow row : rows) {
            ordersSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getOrderRevenue()));
            foodResSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getFoodReservationRevenue()));
            eventResSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getEventReservationRevenue()));
        }

        revenueLineChart.getData().addAll(ordersSeries, foodResSeries, eventResSeries);

        Platform.runLater(() -> {
            applyLineSeriesColor(revenueLineChart, 0, "#3b82f6");
            applyLineSeriesColor(revenueLineChart, 1, "#22c55e");
            applyLineSeriesColor(revenueLineChart, 2, "#000000");
        });
    }

    // ── Bar chart ─────────────────────────────────────────────────────────

    public static double[] computeQuantityAxisBounds(int maxQty) {
        if (maxQty <= 0) {
            return new double[]{ 10.0, 2.0 };
        }
        double rawStep = Math.max(1.0, Math.ceil(maxQty / 5.0));
        double exp = Math.pow(10.0, Math.floor(Math.log10(rawStep)));
        double norm = rawStep / exp;
        double niceNorm = norm <= 1.0 ? 1.0 : norm <= 2.0 ? 2.0 : norm <= 5.0 ? 5.0 : 10.0;
        double tickUnit = Math.max(1.0, niceNorm * exp);
        double upperBound = Math.ceil(maxQty / tickUnit) * tickUnit;
        if (upperBound <= maxQty) {
            upperBound += tickUnit;
        }
        return new double[]{ upperBound, tickUnit };
    }

    private void updateBestSellerBarChart(List<SalesReportModel.ProductPerformanceRow> rows) {
        if (bestSellerBarChart == null || rows == null) return;
        bestSellerBarChart.getData().clear();

        int limit = Math.min(10, rows.size());
        int maxQty = 0;
        for (int i = 0; i < limit; i++) {
            maxQty = Math.max(maxQty, rows.get(i).getQuantitySold());
        }

        if (bestSellerBarChart.getYAxis() instanceof NumberAxis yAxis) {
            double[] bounds = computeQuantityAxisBounds(maxQty);
            yAxis.setAutoRanging(false);
            yAxis.setLowerBound(0);
            yAxis.setUpperBound(bounds[0]);
            yAxis.setTickUnit(bounds[1]);
            yAxis.setMinorTickVisible(false);
        }

        // Do not add an empty Series when there are no sales; keeps chart and axis clean.
        if (limit == 0) {
            return;
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Quantity Sold");

        for (int i = 0; i < limit; i++) {
            series.getData().add(new XYChart.Data<>(rows.get(i).getFoodName(), rows.get(i).getQuantitySold()));
        }

        bestSellerBarChart.getData().add(series);

        Platform.runLater(() -> {
            for (int i = 0; i < series.getData().size(); i++) {
                XYChart.Data<String, Number> dataPoint = series.getData().get(i);
                String color = BAR_COLORS[i % BAR_COLORS.length];
                if (dataPoint.getNode() != null) {
                    dataPoint.getNode().setStyle(
                            "-fx-bar-fill: " + color + ";" +
                                    "-fx-background-color: " + color + ";" +
                                    "-fx-background-radius: 4 4 0 0;"
                    );
                }
            }
            if (series.getNode() != null) {
                series.getNode().setStyle("-fx-stroke: transparent;");
            }
        });
    }

    // ── Chart color helpers ───────────────────────────────────────────────

    private String getStatusColor(String status) {
        if (status == null) return "#f59e0b";
        return switch (status.trim()) {
            case "Completed" -> "#22c55e";
            case "Cancelled" -> "#ef4444";
            case "Confirmed" -> "#3b82f6";
            case "Pending"   -> "#f59e0b";
            default          -> "#a855f7";
        };
    }

    private void applyLineSeriesColor(LineChart<String, Number> chart, int seriesIndex, String hexColor) {
        try {
            if (seriesIndex >= chart.getData().size()) return;
            XYChart.Series<String, Number> series = chart.getData().get(seriesIndex);
            if (series.getNode() != null) {
                series.getNode().setStyle("-fx-stroke: " + hexColor + "; -fx-stroke-width: 2.5px;");
            }
            for (XYChart.Data<String, Number> dp : series.getData()) {
                if (dp.getNode() != null) {
                    dp.getNode().setStyle(
                            "-fx-background-color: " + hexColor + ";" +
                                    "-fx-background-radius: 5px; -fx-padding: 4px;");
                }
            }
        } catch (Exception ignored) {}
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — Export
    // ══════════════════════════════════════════════════════════════════════

    @FXML private void handleExportCSV() {
        if (cachedSummary == null) { showSalesError("No data loaded yet."); return; }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sales Report (CSV)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));
        File file = chooser.showSaveDialog(null);
        if (file == null) return;

        // Force .csv extension
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        final File finalFile = file;
        showSalesLoading(true, "Generating CSV report...");

        Thread t = new Thread(() -> {
            try {
                // ✅ FIXED: now calls csvExporter.exportToCSV() with correct parameter order
                File saved = csvExporter.exportToCSV(
                        cachedSummary,
                        cachedOrders,
                        cachedResSales,
                        cachedProducts,
                        cachedIngredients,
                        cachedPackaging,
                        cachedPayments,
                        cachedGrossProfit,
                        cachedMonthlyTrend,
                        cachedResStatus,
                        cachedFoodResStatus,
                        currentStartDate,
                        currentEndDate,
                        finalFile);

                Platform.runLater(() -> {
                    showSalesLoading(false, "");
                    showSalesSuccess("CSV report saved to:\n" + saved.getAbsolutePath()
                            + "\n\nTip: Open in Excel via File > Open, not double-click.");
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showSalesLoading(false, "");
                    showSalesError("CSV export failed: " + ex.getMessage());
                    ex.printStackTrace();
                });
            }
        }, "SalesReport-ExportCSV");
        t.setDaemon(true);
        t.start();
    }

    @FXML private void handleExportHTML() {
        if (cachedSummary == null) { showSalesError("No data loaded yet."); return; }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sales Report (HTML/PDF)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".html");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("HTML Report (*.html)", "*.html"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));
        File file = chooser.showSaveDialog(null);
        if (file == null) return;
        showSalesLoading(true, "Generating HTML report...");
        Thread t = new Thread(() -> {
            try {
                File saved = pdfExporter.exportToHTML(
                        cachedSummary, cachedOrders, cachedResSales,
                        cachedProducts, cachedIngredients, cachedPackaging,
                        cachedPayments, cachedGrossProfit, cachedResStatus,
                        cachedFoodResStatus,
                        cachedMonthlyTrend, currentStartDate, currentEndDate, file);
                Platform.runLater(() -> {
                    showSalesLoading(false, "");
                    showSalesSuccess("HTML report saved!\n\nOpen in browser → Ctrl+P → Save as PDF\n\nFile: " + saved.getAbsolutePath());
                    try { java.awt.Desktop.getDesktop().open(saved); } catch (Exception ignored) {}
                });
            } catch (Exception ex) {
                Platform.runLater(() -> { showSalesLoading(false, ""); showSalesError("HTML export failed: " + ex.getMessage()); });
            }
        }, "SalesReport-ExportHTML");
        t.setDaemon(true);
        t.start();
    }

    // ══════════════════════════════════════════════════════════════════════
    // SALES REPORT — UI Helpers
    // ══════════════════════════════════════════════════════════════════════

    private void showSalesLoading(boolean show, String message) {
        if (loadingOverlay != null) { loadingOverlay.setVisible(show); loadingOverlay.setManaged(show); }
        if (lblLoading != null && message != null && !message.isEmpty()) lblLoading.setText(message);
        if (btnRefresh != null) btnRefresh.setDisable(show);
    }

    private void updateLastRefreshTime() {
        if (lblLastRefresh != null)
            lblLastRefresh.setText("Last refreshed: " + LocalTime.now().format(TIME_FMT));
    }

    private void setLabel(Label label, String text) { if (label != null) label.setText(text); }
    private String fmtCurrency(double val)           { return String.format("₱%,.2f", val); }

    private void showSalesError(String msg) {
        Alert a = new Alert(Alert.AlertType.ERROR);
        a.setTitle("Sales Report"); a.setHeaderText("Error"); a.setContentText(msg); a.show();
    }

    private void showSalesSuccess(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle("Export Successful"); a.setHeaderText("Report Saved"); a.setContentText(msg); a.show();
    }

    // ── TableCell factories ───────────────────────────────────────────────

    private <S> TableCell<S, Double> currencyCell() {
        return new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); setStyle(""); return; }
                setText(String.format("₱%,.2f", val));
                setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-alignment: CENTER-RIGHT;");
            }
        };
    }

    private <S> TableCell<S, Double> decimalCell() {
        return new TableCell<>() {
            @Override protected void updateItem(Double val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); return; }
                setText(String.format("%.2f", val));
                setStyle("-fx-alignment: CENTER-RIGHT;");
            }
        };
    }

    private <S> TableCell<S, String> statusBadgeCell() {
        return new TableCell<>() {
            @Override protected void updateItem(String val, boolean empty) {
                super.updateItem(val, empty);
                if (empty || val == null) { setText(null); setStyle(""); return; }
                setText(val);
                switch (val) {
                    case "Completed" -> setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                    case "Cancelled" -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                    case "Confirmed" -> setStyle("-fx-text-fill: #4a6cf7; -fx-font-weight: bold;");
                    default          -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                }
            }
        };
    }

    // ── General Helpers ───────────────────────────────────────────────────

    private String nullToEmpty(String s) { return s == null ? "" : s; }

    private void setStatus(String message) { if (statusLabel != null) statusLabel.setText(message); }

    private void showWarning(String title, String message) {
        showWarning(title, message, null);
    }

    private void showWarning(String title, String message, String iconFileName) {
        Alert a = new Alert(Alert.AlertType.WARNING);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(message);
        if (iconFileName != null) applyDialogIcon(a, iconFileName);
        a.showAndWait();
    }

    private void applyDialogIcon(Dialog<?> dialog, String iconFileName) {
        dialog.setOnShown(event -> {
            if (dialog.getDialogPane().getScene() == null) return;
            if (!(dialog.getDialogPane().getScene().getWindow() instanceof Stage stage)) return;

            java.net.URL iconUrl = getClass().getResource(
                    "/com/example/orderingsystem/Zeny's & Kids Cuisine Image/" + iconFileName);

            if (iconUrl != null) {
                stage.getIcons().setAll(new Image(iconUrl.toExternalForm()));
            } else {
                System.err.println("Dialog icon not found: " + iconFileName);
            }
        });
    }

    // ══════════════════════════════════════════════════════════════════════
    // INNER CLASSES
    // ══════════════════════════════════════════════════════════════════════

    public static class ResHistoryRow {
        public int    id;
        public String name, contact, type, date, packageDisplay, address,
                status, paymentMethod, paymentType, notes, completedDate;
        public int    totalGuests;
        public double price, amountPaid, balance;
    }

    private static class ResFoodItemRow {
        final String name;
        final int    quantity;
        final double price;
        final double subtotal;

        ResFoodItemRow(String name, int quantity, double price, double subtotal) {
            this.name     = name;
            this.quantity = quantity;
            this.price    = price;
            this.subtotal = subtotal;
        }
    }
}