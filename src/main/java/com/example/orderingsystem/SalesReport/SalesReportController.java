package com.example.orderingsystem.SalesReport;

import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.util.Duration;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * SalesReportController — MVC Controller for the Sales Report module.
 *
 * Architecture:
 * - All DB calls go through SalesReportService (background threads)
 * - Results are applied to ObservableLists on the FX thread
 * - Auto-refresh via JavaFX Timeline (every 30 seconds)
 * - Date range filter drives ALL report sections
 *
 * UI Layout:
 * - Top: Date range filter + Refresh + Export buttons
 * - Dashboard: KPI cards grid
 * - TabPane: Orders | Reservations | Products | Costs | Profit | Charts | Export
 */
public class SalesReportController {

    // ── Date Filter ───────────────────────────────────────────────────────────
    @FXML private ToggleButton btnToday, btnThisWeek, btnThisMonth, btnCustom;
    @FXML private ToggleGroup  dateToggleGroup;
    @FXML private DatePicker   startDatePicker, endDatePicker;
    @FXML private HBox         customDateBox;
    @FXML private Label        lblCurrentRange;
    @FXML private Button       btnRefresh;
    @FXML private Label        lblLastRefresh;

    // ── Dashboard KPI Labels ──────────────────────────────────────────────────
    @FXML private Label kpiSalesToday, kpiSalesWeek, kpiSalesMonth;
    @FXML private Label kpiTotalOrders, kpiTotalReservations, kpiAvgOrder;
    @FXML private Label kpiPending, kpiCompleted, kpiCancelled;
    @FXML private Label kpiFoodRevenue, kpiResRevenue, kpiTotalRevenue;

    // ── Order Sales Table ─────────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.OrderSalesRow> orderSalesTable;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, String>  colOrderDate;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Integer> colOrderCount;
    @FXML private TableColumn<SalesReportModel.OrderSalesRow, Double>  colOrderRevenue;
    @FXML private Label lblOrderTotalRevenue, lblOrderTotalCount, lblOrderAvg;

    // ── Reservation Sales Table ───────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.ReservationSalesRow> resSalesTable;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, String>  colResPackage;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, Integer> colResBookings;
    @FXML private TableColumn<SalesReportModel.ReservationSalesRow, Double>  colResRevenue;
    @FXML private Label lblResTotalRevenue, lblResEvents, lblResAvg;

    // ── Combined Revenue Table ────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.CombinedRevenueRow> combinedTable;
    @FXML private TableColumn<SalesReportModel.CombinedRevenueRow, String> colCombinedSource;
    @FXML private TableColumn<SalesReportModel.CombinedRevenueRow, Double> colCombinedRevenue;

    // ── Product Table ─────────────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.ProductPerformanceRow> productTable;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, String>  colProductName;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, Integer> colProductQty;
    @FXML private TableColumn<SalesReportModel.ProductPerformanceRow, Double>  colProductRevenue;

    // ── Payment Table ─────────────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.PaymentMethodRow> paymentTable;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, String>  colPaymentMethod;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, Double>  colPaymentRevenue;
    @FXML private TableColumn<SalesReportModel.PaymentMethodRow, Integer> colPaymentCount;

    // ── Ingredient Cost Table ─────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.IngredientCostRow> ingredientTable;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, String> colIngredient;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, Double> colIngQty;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, String> colIngUnit;
    @FXML private TableColumn<SalesReportModel.IngredientCostRow, Double> colIngCost;
    @FXML private Label lblIngTotalCost;

    // ── Packaging Cost Table ──────────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.PackagingCostRow> packagingTable;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, String> colPackagingItem;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, Double> colPkgQty;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, String> colPkgUnit;
    @FXML private TableColumn<SalesReportModel.PackagingCostRow, Double> colPkgCost;
    @FXML private Label lblPkgTotalCost;

    // ── Gross Profit ──────────────────────────────────────────────────────────
    @FXML private Label gpRevenue, gpIngCost, gpPkgCost, gpProfit, gpMargin;
    @FXML private ProgressBar gpMarginBar;

    // ── Reservation Status Table ──────────────────────────────────────────────
    @FXML private TableView<SalesReportModel.ReservationStatusRow> resStatusTable;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, String>  colResStatus;
    @FXML private TableColumn<SalesReportModel.ReservationStatusRow, Integer> colResStatusCount;

    // ── Charts ────────────────────────────────────────────────────────────────
    @FXML private LineChart<String, Number>   revenueLineChart;
    @FXML private PieChart                    paymentPieChart;
    @FXML private BarChart<String, Number>    bestSellerBarChart;
    @FXML private PieChart                    resStatusPieChart;
    @FXML private PieChart                    revenueSourcePieChart;

    // ── Loading Overlay ───────────────────────────────────────────────────────
    @FXML private StackPane loadingOverlay;
    @FXML private Label     lblLoading;

    // ── State ─────────────────────────────────────────────────────────────────
    private final SalesReportService service = new SalesReportService();
    private final SalesReportExcelExporter csvExporter = new SalesReportExcelExporter();
    private final SalesReportPDFExporter   pdfExporter = new SalesReportPDFExporter();

    private LocalDate currentStartDate = LocalDate.now();
    private LocalDate currentEndDate   = LocalDate.now();
    private Timeline  autoRefreshTimeline;

    // Cached data for export
    private SalesReportModel.DashboardSummary         cachedSummary;
    private List<SalesReportModel.OrderSalesRow>      cachedOrders;
    private List<SalesReportModel.ReservationSalesRow> cachedResSales;
    private List<SalesReportModel.ProductPerformanceRow> cachedProducts;
    private List<SalesReportModel.IngredientCostRow>  cachedIngredients;
    private List<SalesReportModel.PackagingCostRow>   cachedPackaging;
    private List<SalesReportModel.PaymentMethodRow>   cachedPayments;
    private SalesReportModel.GrossProfit              cachedGrossProfit;
    private List<SalesReportModel.ReservationStatusRow> cachedResStatus;
    private List<SalesReportModel.MonthlyTrendRow>    cachedMonthlyTrend;

    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter TIME_FMT     = DateTimeFormatter.ofPattern("HH:mm:ss");

    // ── Observable Lists ──────────────────────────────────────────────────────
    private final ObservableList<SalesReportModel.OrderSalesRow>       orderSalesList   = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationSalesRow> resSalesList     = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.CombinedRevenueRow>  combinedList     = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ProductPerformanceRow> productList    = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PaymentMethodRow>    paymentList      = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.IngredientCostRow>   ingredientList   = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PackagingCostRow>    packagingList    = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationStatusRow> resStatusList   = FXCollections.observableArrayList();

    // ═══════════════════════════════════════════════════════════
    // Initialize
    // ═══════════════════════════════════════════════════════════

    @FXML
    public void initialize() {
        setupTableColumns();
        setupDateFilter();
        setupAutoRefresh();
        // Load today's data on startup
        applyDateRange(SalesReportModel.DateRangeType.TODAY);
    }

    // ── Table Column Setup ────────────────────────────────────────────────────

    private void setupTableColumns() {
        // Order Sales
        colOrderDate.setCellValueFactory(d -> d.getValue().dateProperty());
        colOrderCount.setCellValueFactory(d -> d.getValue().orderCountProperty().asObject());
        colOrderRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colOrderRevenue.setCellFactory(col -> currencyCell());
        orderSalesTable.setItems(orderSalesList);

        // Reservation Sales
        colResPackage.setCellValueFactory(d -> d.getValue().packageNameProperty());
        colResBookings.setCellValueFactory(d -> d.getValue().bookingsProperty().asObject());
        colResRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colResRevenue.setCellFactory(col -> currencyCell());
        resSalesTable.setItems(resSalesList);

        // Combined Revenue
        colCombinedSource.setCellValueFactory(d -> d.getValue().sourceProperty());
        colCombinedRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colCombinedRevenue.setCellFactory(col -> currencyCell());
        combinedTable.setItems(combinedList);

        // Product Performance
        colProductName.setCellValueFactory(d -> d.getValue().foodNameProperty());
        colProductQty.setCellValueFactory(d -> d.getValue().quantitySoldProperty().asObject());
        colProductRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colProductRevenue.setCellFactory(col -> currencyCell());
        productTable.setItems(productList);

        // Payment Methods
        colPaymentMethod.setCellValueFactory(d -> d.getValue().paymentMethodProperty());
        colPaymentRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colPaymentRevenue.setCellFactory(col -> currencyCell());
        colPaymentCount.setCellValueFactory(d -> d.getValue().countProperty().asObject());
        paymentTable.setItems(paymentList);

        // Ingredient Costs
        colIngredient.setCellValueFactory(d -> d.getValue().ingredientProperty());
        colIngQty.setCellValueFactory(d -> d.getValue().usedQuantityProperty().asObject());
        colIngQty.setCellFactory(col -> decimalCell());
        colIngUnit.setCellValueFactory(d -> d.getValue().unitProperty());
        colIngCost.setCellValueFactory(d -> d.getValue().costProperty().asObject());
        colIngCost.setCellFactory(col -> currencyCell());
        ingredientTable.setItems(ingredientList);

        // Packaging Costs
        colPackagingItem.setCellValueFactory(d -> d.getValue().packagingItemProperty());
        colPkgQty.setCellValueFactory(d -> d.getValue().usedQuantityProperty().asObject());
        colPkgQty.setCellFactory(col -> decimalCell());
        colPkgUnit.setCellValueFactory(d -> d.getValue().unitProperty());
        colPkgCost.setCellValueFactory(d -> d.getValue().costProperty().asObject());
        colPkgCost.setCellFactory(col -> currencyCell());
        packagingTable.setItems(packagingList);

        // Reservation Status
        colResStatus.setCellValueFactory(d -> d.getValue().statusProperty());
        colResStatus.setCellFactory(col -> statusBadgeCell());
        colResStatusCount.setCellValueFactory(d -> d.getValue().countProperty().asObject());
        resStatusTable.setItems(resStatusList);
    }

    // ── Date Filter Setup ─────────────────────────────────────────────────────

    private void setupDateFilter() {
        // Default: custom date box hidden
        if (customDateBox != null) {
            customDateBox.setVisible(false);
            customDateBox.setManaged(false);
        }

        // Initialize date pickers to today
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
                if      (newT == btnToday)    applyDateRange(SalesReportModel.DateRangeType.TODAY);
                else if (newT == btnThisWeek) applyDateRange(SalesReportModel.DateRangeType.THIS_WEEK);
                else if (newT == btnThisMonth)applyDateRange(SalesReportModel.DateRangeType.THIS_MONTH);
                // CUSTOM is applied via Apply button
            });
        }
    }

    private void applyDateRange(SalesReportModel.DateRangeType type) {
        LocalDate today = LocalDate.now();
        switch (type) {
            case TODAY     -> { currentStartDate = today; currentEndDate = today; }
            case THIS_WEEK -> {
                currentStartDate = today.with(java.time.DayOfWeek.MONDAY);
                currentEndDate   = today;
            }
            case THIS_MONTH -> {
                currentStartDate = today.withDayOfMonth(1);
                currentEndDate   = today;
            }
            case CUSTOM -> {
                if (startDatePicker != null && startDatePicker.getValue() != null)
                    currentStartDate = startDatePicker.getValue();
                if (endDatePicker != null && endDatePicker.getValue() != null)
                    currentEndDate = endDatePicker.getValue();
            }
        }
        updateRangeLabel();
        loadAllData();
    }

    @FXML
    private void handleApplyCustomRange() {
        applyDateRange(SalesReportModel.DateRangeType.CUSTOM);
    }

    @FXML
    private void handleRefresh() {
        loadAllData();
    }

    private void updateRangeLabel() {
        if (lblCurrentRange != null) {
            lblCurrentRange.setText(
                    currentStartDate.format(DISPLAY_FMT) + "  →  " + currentEndDate.format(DISPLAY_FMT));
        }
    }

    // ── Auto-Refresh (every 30 seconds) ──────────────────────────────────────

    private void setupAutoRefresh() {
        autoRefreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(30), e -> {
                    System.out.println("[SalesReport] Auto-refreshing...");
                    loadAllData();
                })
        );
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    /** Call this when the scene is closed to stop the auto-refresh timer. */
    public void stopAutoRefresh() {
        if (autoRefreshTimeline != null) autoRefreshTimeline.stop();
    }

    // ── Data Loading ──────────────────────────────────────────────────────────

    /**
     * Loads all report sections asynchronously in one background task.
     * Shows a loading overlay while fetching.
     */
    private void loadAllData() {
        showLoading(true, "Loading reports...");

        service.loadAllReports(
                currentStartDate, currentEndDate,
                data -> {
                    // All callbacks arrive on FX thread
                    applyDashboard(data.summary);
                    applyOrderSales(data.orderSales);
                    applyResSales(data.reservationSales);
                    applyCombinedRevenue(data.combinedRevenue);
                    applyProducts(data.productPerformance);
                    applyPayments(data.paymentMethods);
                    applyIngredients(data.ingredientCosts);
                    applyPackaging(data.packagingCosts);
                    applyGrossProfit(data.grossProfit);
                    applyResStatus(data.reservationStatus);
                    applyMonthlyTrend(data.monthlyTrend);
                    updateCharts(data);

                    // Cache for export
                    cachedSummary      = data.summary;
                    cachedOrders       = data.orderSales;
                    cachedResSales     = data.reservationSales;
                    cachedProducts     = data.productPerformance;
                    cachedIngredients  = data.ingredientCosts;
                    cachedPackaging    = data.packagingCosts;
                    cachedPayments     = data.paymentMethods;
                    cachedGrossProfit  = data.grossProfit;
                    cachedResStatus    = data.reservationStatus;
                    cachedMonthlyTrend = data.monthlyTrend;

                    showLoading(false, "");
                    updateLastRefreshTime();
                },
                ex -> {
                    showLoading(false, "");
                    showError("Failed to load report data: " + ex.getMessage());
                    System.err.println("[SalesReport] Error: " + ex.getMessage());
                    ex.printStackTrace();
                }
        );
    }

    // ── Apply Data to UI ──────────────────────────────────────────────────────

    private void applyDashboard(SalesReportModel.DashboardSummary s) {
        if (s == null) return;
        setLabel(kpiSalesToday,        fmt(s.getTotalSalesToday()));
        setLabel(kpiSalesWeek,         fmt(s.getTotalSalesWeek()));
        setLabel(kpiSalesMonth,        fmt(s.getTotalSalesMonth()));
        setLabel(kpiTotalOrders,       String.valueOf(s.getTotalOrders()));
        setLabel(kpiTotalReservations, String.valueOf(s.getTotalReservations()));
        setLabel(kpiAvgOrder,          fmt(s.getAverageOrderValue()));
        setLabel(kpiPending,           String.valueOf(s.getPendingOrders()));
        setLabel(kpiCompleted,         String.valueOf(s.getCompletedOrders()));
        setLabel(kpiCancelled,         String.valueOf(s.getCancelledOrders()));
        setLabel(kpiFoodRevenue,       fmt(s.getFoodRevenue()));
        setLabel(kpiResRevenue,        fmt(s.getReservationRevenue()));
        setLabel(kpiTotalRevenue,      fmt(s.getTotalRevenue()));
    }

    private void applyOrderSales(List<SalesReportModel.OrderSalesRow> rows) {
        orderSalesList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.OrderSalesRow::getRevenue).sum();
        int    count = rows.stream().mapToInt(SalesReportModel.OrderSalesRow::getOrderCount).sum();
        setLabel(lblOrderTotalRevenue, fmt(total));
        setLabel(lblOrderTotalCount,   String.valueOf(count));
        setLabel(lblOrderAvg,          fmt(count > 0 ? total / count : 0));
    }

    private void applyResSales(List<SalesReportModel.ReservationSalesRow> rows) {
        resSalesList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.ReservationSalesRow::getRevenue).sum();
        int    count = rows.stream().mapToInt(SalesReportModel.ReservationSalesRow::getBookings).sum();
        setLabel(lblResTotalRevenue, fmt(total));
        setLabel(lblResEvents,       String.valueOf(count));
        setLabel(lblResAvg,          fmt(count > 0 ? total / count : 0));
    }

    private void applyCombinedRevenue(List<SalesReportModel.CombinedRevenueRow> rows) {
        combinedList.setAll(rows);
    }

    private void applyProducts(List<SalesReportModel.ProductPerformanceRow> rows) {
        productList.setAll(rows);
    }

    private void applyPayments(List<SalesReportModel.PaymentMethodRow> rows) {
        paymentList.setAll(rows);
    }

    private void applyIngredients(List<SalesReportModel.IngredientCostRow> rows) {
        ingredientList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.IngredientCostRow::getCost).sum();
        setLabel(lblIngTotalCost, "Total Ingredient Cost: " + fmt(total));
    }

    private void applyPackaging(List<SalesReportModel.PackagingCostRow> rows) {
        packagingList.setAll(rows);
        double total = rows.stream().mapToDouble(SalesReportModel.PackagingCostRow::getCost).sum();
        setLabel(lblPkgTotalCost, "Total Packaging Cost: " + fmt(total));
    }

    private void applyGrossProfit(SalesReportModel.GrossProfit gp) {
        if (gp == null) return;
        setLabel(gpRevenue, fmt(gp.getRevenue()));
        setLabel(gpIngCost, fmt(gp.getIngredientCost()));
        setLabel(gpPkgCost, fmt(gp.getPackagingCost()));
        setLabel(gpProfit,  fmt(gp.getGrossProfit()));
        setLabel(gpMargin,  String.format("%.1f%%", gp.getGrossMarginPercent()));

        if (gpMarginBar != null) {
            double progress = Math.min(1.0, Math.max(0.0, gp.getGrossMarginPercent() / 100.0));
            gpMarginBar.setProgress(progress);
            // Color the bar based on health
            String color = progress >= 0.5 ? "#22c55e" : progress >= 0.3 ? "#f59e0b" : "#ef4444";
            gpMarginBar.setStyle("-fx-accent: " + color + ";");
        }

        // Color the profit label
        if (gpProfit != null) {
            gpProfit.setStyle(gp.getGrossProfit() >= 0
                    ? "-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-font-size: 18px;"
                    : "-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-font-size: 18px;");
        }
    }

    private void applyResStatus(List<SalesReportModel.ReservationStatusRow> rows) {
        resStatusList.setAll(rows);
    }

    private void applyMonthlyTrend(List<SalesReportModel.MonthlyTrendRow> rows) {
        // Monthly trend is shown in charts
    }

    // ── Chart Updates ─────────────────────────────────────────────────────────

    private void updateCharts(SalesReportService.AllReportData data) {
        updateRevenueLineChart(data.monthlyTrend);
        updatePaymentPieChart(data.paymentMethods);
        updateBestSellerBarChart(data.productPerformance);
        updateResStatusPieChart(data.reservationStatus);
        updateRevenueSourcePieChart(data.summary);
    }

    /** Section 13: Monthly Trend — LineChart with Food + Reservation + Total series */
    private void updateRevenueLineChart(List<SalesReportModel.MonthlyTrendRow> rows) {
        if (revenueLineChart == null || rows == null) return;
        revenueLineChart.getData().clear();

        XYChart.Series<String, Number> foodSeries  = new XYChart.Series<>();
        foodSeries.setName("Food Revenue");
        XYChart.Series<String, Number> resSeries   = new XYChart.Series<>();
        resSeries.setName("Reservation Revenue");
        XYChart.Series<String, Number> totalSeries = new XYChart.Series<>();
        totalSeries.setName("Total Revenue");

        for (SalesReportModel.MonthlyTrendRow row : rows) {
            foodSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getFoodRevenue()));
            resSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getReservationRevenue()));
            totalSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getTotalRevenue()));
        }
        revenueLineChart.getData().addAll(foodSeries, resSeries, totalSeries);
    }

    /** Section 8 Chart: Payment Method PieChart */
    private void updatePaymentPieChart(List<SalesReportModel.PaymentMethodRow> rows) {
        if (paymentPieChart == null || rows == null) return;
        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();
        for (SalesReportModel.PaymentMethodRow row : rows) {
            slices.add(new PieChart.Data(
                    row.getPaymentMethod() + " (" + fmt(row.getRevenue()) + ")",
                    row.getRevenue()
            ));
        }
        paymentPieChart.setData(slices);
    }

    /** Section 6 Chart: Best Seller BarChart */
    private void updateBestSellerBarChart(List<SalesReportModel.ProductPerformanceRow> rows) {
        if (bestSellerBarChart == null || rows == null) return;
        bestSellerBarChart.getData().clear();

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Quantity Sold");

        int limit = Math.min(10, rows.size());
        for (int i = 0; i < limit; i++) {
            SalesReportModel.ProductPerformanceRow row = rows.get(i);
            series.getData().add(new XYChart.Data<>(row.getFoodName(), row.getQuantitySold()));
        }
        bestSellerBarChart.getData().add(series);
    }

    /** Section 12 Chart: Reservation Status PieChart */
    private void updateResStatusPieChart(List<SalesReportModel.ReservationStatusRow> rows) {
        if (resStatusPieChart == null || rows == null) return;
        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();
        for (SalesReportModel.ReservationStatusRow row : rows) {
            slices.add(new PieChart.Data(row.getStatus() + " (" + row.getCount() + ")", row.getCount()));
        }
        resStatusPieChart.setData(slices);
    }

    /** Section 5 Chart: Revenue Source PieChart */
    private void updateRevenueSourcePieChart(SalesReportModel.DashboardSummary summary) {
        if (revenueSourcePieChart == null || summary == null) return;
        revenueSourcePieChart.setData(FXCollections.observableArrayList(
                new PieChart.Data("Food Orders (" + fmt(summary.getFoodRevenue()) + ")",       summary.getFoodRevenue()),
                new PieChart.Data("Reservations (" + fmt(summary.getReservationRevenue()) + ")", summary.getReservationRevenue())
        ));
    }

    // ── Export Actions ────────────────────────────────────────────────────────

    @FXML
    private void handleExportCSV() {
        if (!hasData()) { showError("No data loaded. Please wait for the report to load first."); return; }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sales Report (CSV)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".csv");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));

        File file = chooser.showSaveDialog(null);
        if (file == null) return;

        showLoading(true, "Generating CSV report...");

        // Run export on background thread (file I/O)
        Thread t = new Thread(() -> {
            try {
                File saved = csvExporter.exportToCSV(
                        cachedSummary, cachedOrders, cachedResSales,
                        cachedProducts, cachedIngredients, cachedPackaging,
                        cachedPayments, cachedGrossProfit, cachedMonthlyTrend,
                        currentStartDate, currentEndDate, file);

                Platform.runLater(() -> {
                    showLoading(false, "");
                    showSuccess("CSV report saved to:\n" + saved.getAbsolutePath());
                    // Open the file
                    try { java.awt.Desktop.getDesktop().open(saved); } catch (Exception ignored) {}
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showLoading(false, "");
                    showError("CSV export failed: " + ex.getMessage());
                });
            }
        }, "SalesReport-ExportCSV");
        t.setDaemon(true);
        t.start();
    }

    @FXML
    private void handleExportHTML() {
        if (!hasData()) { showError("No data loaded. Please wait for the report to load first."); return; }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sales Report (HTML/PDF)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".html");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("HTML Report (*.html)", "*.html"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));

        File file = chooser.showSaveDialog(null);
        if (file == null) return;

        showLoading(true, "Generating HTML report...");

        Thread t = new Thread(() -> {
            try {
                File saved = pdfExporter.exportToHTML(
                        cachedSummary, cachedOrders, cachedResSales,
                        cachedProducts, cachedIngredients, cachedPackaging,
                        cachedPayments, cachedGrossProfit, cachedResStatus,
                        cachedMonthlyTrend,
                        currentStartDate, currentEndDate, file);

                Platform.runLater(() -> {
                    showLoading(false, "");
                    showSuccess("HTML report saved!\n\nOpen in browser and press Ctrl+P → Save as PDF\n\nFile: " + saved.getAbsolutePath());
                    try { java.awt.Desktop.getDesktop().open(saved); } catch (Exception ignored) {}
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showLoading(false, "");
                    showError("HTML export failed: " + ex.getMessage());
                });
            }
        }, "SalesReport-ExportHTML");
        t.setDaemon(true);
        t.start();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void showLoading(boolean show, String message) {
        if (loadingOverlay != null) {
            loadingOverlay.setVisible(show);
            loadingOverlay.setManaged(show);
        }
        if (lblLoading != null && message != null && !message.isEmpty()) {
            lblLoading.setText(message);
        }
        if (btnRefresh != null) btnRefresh.setDisable(show);
    }

    private void updateLastRefreshTime() {
        if (lblLastRefresh != null) {
            lblLastRefresh.setText("Last refreshed: " +
                    java.time.LocalTime.now().format(TIME_FMT));
        }
    }

    private boolean hasData() { return cachedSummary != null; }

    private void setLabel(Label label, String text) {
        if (label != null) label.setText(text);
    }

    private String fmt(double val) {
        return String.format("₱%,.2f", val);
    }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Sales Report");
        alert.setHeaderText("Error");
        alert.setContentText(msg);
        alert.show();
    }

    private void showSuccess(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Export Successful");
        alert.setHeaderText("Report Saved");
        alert.setContentText(msg);
        alert.show();
    }

    // ── Custom TableCell factories ────────────────────────────────────────────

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
                    case "Completed"  -> setStyle("-fx-text-fill: #22c55e; -fx-font-weight: bold;");
                    case "Cancelled"  -> setStyle("-fx-text-fill: #ef4444; -fx-font-weight: bold;");
                    case "Confirmed"  -> setStyle("-fx-text-fill: #4a6cf7; -fx-font-weight: bold;");
                    default           -> setStyle("-fx-text-fill: #f59e0b; -fx-font-weight: bold;");
                }
            }
        };
    }
}