package com.example.orderingsystem.SalesReport;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.chart.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.animation.Timeline;
import javafx.animation.KeyFrame;
import javafx.util.Duration;
import javafx.util.StringConverter;

import java.io.File;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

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

    // ── Regular Orders Metrics ────────────────────────────────────────────────
    @FXML private Label kpiRegularOrderCount;
    @FXML private Label kpiRegularOrderRevenue;
    @FXML private Label kpiRegularOrderPending;
    @FXML private Label kpiRegularOrderCompleted;
    @FXML private Label kpiRegularOrderCancelled;
    @FXML private Label kpiRegularOrderAvg;

    // ── Food Reservation Metrics ──────────────────────────────────────────────
    @FXML private Label kpiFoodResCount;
    @FXML private Label kpiFoodResRevenue;
    @FXML private Label kpiFoodResPending;
    @FXML private Label kpiFoodResCompleted;
    @FXML private Label kpiFoodResCancelled;
    @FXML private Label kpiFoodResAvg;

    // ── Event Reservation Metrics ─────────────────────────────────────────────
    @FXML private Label kpiEventResCount;
    @FXML private Label kpiEventResRevenue;
    @FXML private Label kpiEventResPending;
    @FXML private Label kpiEventResCompleted;
    @FXML private Label kpiEventResCancelled;
    @FXML private Label kpiEventResAvg;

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
    private final SalesReportService       service     = new SalesReportService();
    private final SalesReportExcelExporter csvExporter = new SalesReportExcelExporter();
    private final SalesReportPDFExporter   pdfExporter = new SalesReportPDFExporter();

    private SalesReportModel.DateRangeType currentRangeType = SalesReportModel.DateRangeType.TODAY;
    private LocalDate currentStartDate = LocalDate.now();
    private LocalDate currentEndDate   = LocalDate.now();
    private Timeline  autoRefreshTimeline;

    private SalesReportModel.DashboardSummary            cachedSummary;
    private List<SalesReportModel.OrderSalesRow>         cachedOrders;
    private List<SalesReportModel.ReservationSalesRow>   cachedResSales;
    private List<SalesReportModel.ProductPerformanceRow> cachedProducts;
    private List<SalesReportModel.IngredientCostRow>     cachedIngredients;
    private List<SalesReportModel.PackagingCostRow>      cachedPackaging;
    private List<SalesReportModel.PaymentMethodRow>      cachedPayments;
    private SalesReportModel.GrossProfit                 cachedGrossProfit;
    private List<SalesReportModel.ReservationStatusRow>  cachedResStatus;
    private List<SalesReportModel.ReservationStatusRow>  cachedFoodResStatus; // ← CHANGE 1
    private List<SalesReportModel.MonthlyTrendRow>       cachedMonthlyTrend;

    private static final DateTimeFormatter DISPLAY_FMT = DateTimeFormatter.ofPattern("MMM dd, yyyy");
    private static final DateTimeFormatter TIME_FMT    = DateTimeFormatter.ofPattern("HH:mm:ss");

    // ── Chart theme constants ────────────────────────────────────────────────
    private static final String AXIS_TEXT_COLOR   = "#cbd5e1";
    private static final String LEGEND_TEXT_COLOR = "#e2e8f0";
    private static final String PIE_LABEL_COLOR   = "#f1f5f9";
    private static final String[] BAR_PALETTE = {
            "#4a6cf7", "#22c55e", "#f59e0b", "#ef4444", "#a855f7",
            "#06b6d4", "#ec4899", "#84cc16", "#f97316", "#38bdf8"
    };

    private final ObservableList<SalesReportModel.OrderSalesRow>        orderSalesList = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationSalesRow>  resSalesList   = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.CombinedRevenueRow>   combinedList   = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ProductPerformanceRow> productList   = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PaymentMethodRow>     paymentList    = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.IngredientCostRow>    ingredientList = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.PackagingCostRow>     packagingList  = FXCollections.observableArrayList();
    private final ObservableList<SalesReportModel.ReservationStatusRow> resStatusList  = FXCollections.observableArrayList();

    @FXML
    public void initialize() {
        setupTableColumns();
        setupDateFilter();
        setupAutoRefresh();
        applyDateRange(SalesReportModel.DateRangeType.TODAY);
    }

    private void setupTableColumns() {
        colOrderDate.setCellValueFactory(d -> d.getValue().dateProperty());
        colOrderCount.setCellValueFactory(d -> d.getValue().orderCountProperty().asObject());
        colOrderRevenue.setCellValueFactory(d -> d.getValue().revenueProperty().asObject());
        colOrderRevenue.setCellFactory(col -> currencyCell());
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
    }

    private void setupDateFilter() {
        if (customDateBox != null) {
            customDateBox.setVisible(false);
            customDateBox.setManaged(false);
        }

        LocalDate today = LocalDate.now();

        if (startDatePicker != null) {
            startDatePicker.setValue(today.withDayOfMonth(1));
            startDatePicker.setDayCellFactory(picker -> new DateCell() {
                @Override
                public void updateItem(LocalDate date, boolean empty) {
                    super.updateItem(date, empty);
                    setDisable(empty);
                }
            });
            startDatePicker.valueProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal == null) return;
                if (endDatePicker != null
                        && endDatePicker.getValue() != null
                        && endDatePicker.getValue().isBefore(newVal)) {
                    endDatePicker.setValue(newVal);
                }
                updateEndDatePickerConstraints();
                if (btnCustom != null && btnCustom.isSelected()) {
                    updateRangeLabel();
                }
            });
        }

        if (endDatePicker != null) {
            endDatePicker.setValue(today.withDayOfMonth(today.lengthOfMonth()));
            updateEndDatePickerConstraints();
        }

        if (dateToggleGroup != null) {
            dateToggleGroup.selectedToggleProperty().addListener((obs, oldT, newT) -> {
                if (newT == null) {
                    if (oldT != null) oldT.setSelected(true);
                    return;
                }
                boolean isCustom = (newT == btnCustom);
                if (customDateBox != null) {
                    customDateBox.setVisible(isCustom);
                    customDateBox.setManaged(isCustom);
                }
                if      (newT == btnToday)     applyDateRange(SalesReportModel.DateRangeType.TODAY);
                else if (newT == btnThisWeek)  applyDateRange(SalesReportModel.DateRangeType.THIS_WEEK);
                else if (newT == btnThisMonth) applyDateRange(SalesReportModel.DateRangeType.THIS_MONTH);
                else if (newT == btnCustom)    updateRangeLabel();
            });
        }
    }

    private void updateEndDatePickerConstraints() {
        if (endDatePicker == null) return;
        LocalDate minEnd = (startDatePicker != null && startDatePicker.getValue() != null)
                ? startDatePicker.getValue()
                : LocalDate.now().withDayOfMonth(1);

        endDatePicker.setDayCellFactory(picker -> new DateCell() {
            @Override
            public void updateItem(LocalDate date, boolean empty) {
                super.updateItem(date, empty);
                setDisable(empty || date.isBefore(minEnd));
            }
        });
    }

    private LocalDate[] calculateDateRange(SalesReportModel.DateRangeType type) {
        LocalDate today = LocalDate.now();
        LocalDate start, end;

        switch (type) {
            case TODAY -> {
                start = today;
                end   = today;
            }
            case THIS_WEEK -> {
                int dayValue       = today.getDayOfWeek().getValue();
                int daysFromSunday = (dayValue == 7) ? 0 : dayValue;
                start = today.minusDays(daysFromSunday);
                end   = start.plusDays(6);
            }
            case THIS_MONTH -> {
                start = today.withDayOfMonth(1);
                end   = today.withDayOfMonth(today.lengthOfMonth());
            }
            case CUSTOM -> {
                start = (startDatePicker != null && startDatePicker.getValue() != null)
                        ? startDatePicker.getValue()
                        : today.withDayOfMonth(1);
                end = (endDatePicker != null && endDatePicker.getValue() != null)
                        ? endDatePicker.getValue()
                        : today;
                if (start.isAfter(end)) {
                    LocalDate tmp = start; start = end; end = tmp;
                }
            }
            default -> { start = today; end = today; }
        }
        return new LocalDate[]{ start, end };
    }

    private void applyDateRange(SalesReportModel.DateRangeType type) {
        currentRangeType = type;
        LocalDate[] range = calculateDateRange(type);
        currentStartDate  = range[0];
        currentEndDate    = range[1];
        updateRangeLabel();
        loadAllData();
    }

    @FXML
    private void handleApplyCustomRange() {
        applyDateRange(SalesReportModel.DateRangeType.CUSTOM);
    }

    @FXML
    private void handleRefresh() {
        if (currentRangeType != SalesReportModel.DateRangeType.CUSTOM) {
            LocalDate[] range = calculateDateRange(currentRangeType);
            currentStartDate  = range[0];
            currentEndDate    = range[1];
        }
        loadAllData();
    }

    private void updateRangeLabel() {
        if (lblCurrentRange == null) return;

        if (btnCustom != null && btnCustom.isSelected()
                && currentRangeType != SalesReportModel.DateRangeType.CUSTOM) {
            LocalDate previewStart = (startDatePicker != null && startDatePicker.getValue() != null)
                    ? startDatePicker.getValue() : LocalDate.now();
            LocalDate previewEnd   = (endDatePicker   != null && endDatePicker.getValue()   != null)
                    ? endDatePicker.getValue()   : LocalDate.now();
            lblCurrentRange.setText(
                    "📅 " + previewStart.format(DISPLAY_FMT)
                            + "  →  " + previewEnd.format(DISPLAY_FMT)
                            + "  (preview — click Apply)");
            return;
        }

        String label;
        switch (currentRangeType) {
            case TODAY     -> label = "📅 Today — " + currentStartDate.format(DISPLAY_FMT);
            case THIS_WEEK -> label = "📅 This Week — "
                    + currentStartDate.format(DISPLAY_FMT)
                    + "  →  " + currentEndDate.format(DISPLAY_FMT)
                    + "  (Sun – Sat)";
            case THIS_MONTH -> label = "📅 "
                    + currentStartDate.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH)
                    + " " + currentStartDate.getYear()
                    + " — " + currentStartDate.format(DISPLAY_FMT)
                    + "  →  " + currentEndDate.format(DISPLAY_FMT);
            default -> label = "📅 "
                    + currentStartDate.format(DISPLAY_FMT)
                    + "  →  " + currentEndDate.format(DISPLAY_FMT);
        }
        lblCurrentRange.setText(label);
    }

    private void setupAutoRefresh() {
        autoRefreshTimeline = new Timeline(
                new KeyFrame(Duration.seconds(30), e -> {
                    if (currentRangeType != SalesReportModel.DateRangeType.CUSTOM) {
                        LocalDate[] range = calculateDateRange(currentRangeType);
                        currentStartDate  = range[0];
                        currentEndDate    = range[1];
                        updateRangeLabel();
                    }
                    loadAllData();
                })
        );
        autoRefreshTimeline.setCycleCount(Timeline.INDEFINITE);
        autoRefreshTimeline.play();
    }

    public void stopAutoRefresh() {
        if (autoRefreshTimeline != null) autoRefreshTimeline.stop();
    }

    private void loadAllData() {
        showLoading(true, "Loading reports...");

        service.loadAllReports(
                currentStartDate, currentEndDate,
                data -> {
                    applyDashboard(data.summary);
                    applySegmentMetrics(data.summary);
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

                    cachedSummary         = data.summary;
                    cachedOrders          = data.orderSales;
                    cachedResSales        = data.reservationSales;
                    cachedProducts        = data.productPerformance;
                    cachedIngredients     = data.ingredientCosts;
                    cachedPackaging       = data.packagingCosts;
                    cachedPayments        = data.paymentMethods;
                    cachedGrossProfit     = data.grossProfit;
                    cachedResStatus       = data.reservationStatus;
                    cachedFoodResStatus   = data.foodReservationStatus; // ← CHANGE 2
                    cachedMonthlyTrend    = data.monthlyTrend;

                    showLoading(false, "");
                    updateLastRefreshTime();
                },
                ex -> {
                    showLoading(false, "");
                    showError("Failed to load report data: " + ex.getMessage());
                    ex.printStackTrace();
                }
        );
    }

    private void applyDashboard(SalesReportModel.DashboardSummary s) {
        if (s == null) return;
        setLabel(kpiSalesToday,        fmt(s.getTotalSalesToday()));
        setLabel(kpiSalesWeek,         fmt(s.getTotalSalesWeek()));
        setLabel(kpiSalesMonth,        fmt(s.getTotalSalesMonth()));
        setLabel(kpiTotalOrders,       String.valueOf(s.getTotalOrders()));
        setLabel(kpiTotalReservations, String.valueOf(s.getTotalReservations()));
        setLabel(kpiAvgOrder,          fmt(s.getAverageOrderValue()));
        setLabel(kpiPending,   String.valueOf(s.getAllTimePendingTotal()));
        setLabel(kpiCompleted, String.valueOf(s.getAllTimeCompletedTotal()));
        setLabel(kpiCancelled, String.valueOf(s.getAllTimeCancelledTotal()));
        setLabel(kpiFoodRevenue,       fmt(s.getFoodRevenue()));
        setLabel(kpiResRevenue,        fmt(s.getReservationRevenue()));
        setLabel(kpiTotalRevenue,      fmt(s.getTotalRevenue()));
    }

    private void applySegmentMetrics(SalesReportModel.DashboardSummary s) {
        if (s == null) return;

        int regCompleted  = s.getRawOrderCompleted();
        int regPending    = s.getRawOrderPending();
        int regCancelled  = s.getRawOrderCancelled();
        int regTotal      = regCompleted;
        double regRevenue = s.getOrderRevenue();
        double regAvg     = regCompleted > 0 ? regRevenue / regCompleted : 0.0;

        setLabel(kpiRegularOrderCount,     String.valueOf(regTotal));
        setLabel(kpiRegularOrderRevenue,   fmt(regRevenue));
        setLabel(kpiRegularOrderPending,   String.valueOf(regPending));
        setLabel(kpiRegularOrderCompleted, String.valueOf(regCompleted));
        setLabel(kpiRegularOrderCancelled, String.valueOf(regCancelled));
        setLabel(kpiRegularOrderAvg,       fmt(regAvg));

        int foodTotal      = s.getCompletedFoodReservations();
        double foodRevenue = s.getFoodReservationRevenue();
        double foodAvg     = s.getCompletedFoodReservations() > 0
                ? foodRevenue / s.getCompletedFoodReservations()
                : 0.0;

        setLabel(kpiFoodResCount,     String.valueOf(foodTotal));
        setLabel(kpiFoodResRevenue,   fmt(foodRevenue));
        setLabel(kpiFoodResPending,   String.valueOf(s.getPendingFoodReservations()));
        setLabel(kpiFoodResCompleted, String.valueOf(s.getCompletedFoodReservations()));
        setLabel(kpiFoodResCancelled, String.valueOf(s.getCancelledFoodReservations()));
        setLabel(kpiFoodResAvg,       fmt(foodAvg));

        int eventTotal      = s.getCompletedReservations();
        double eventRevenue = s.getReservationRevenue();
        double eventAvg     = s.getCompletedReservations() > 0
                ? eventRevenue / s.getCompletedReservations()
                : 0.0;

        setLabel(kpiEventResCount,     String.valueOf(eventTotal));
        setLabel(kpiEventResRevenue,   fmt(eventRevenue));
        setLabel(kpiEventResPending,   String.valueOf(s.getPendingReservations()));
        setLabel(kpiEventResCompleted, String.valueOf(s.getCompletedReservations()));
        setLabel(kpiEventResCancelled, String.valueOf(s.getCancelledReservations()));
        setLabel(kpiEventResAvg,       fmt(eventAvg));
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

    private void applyCombinedRevenue(List<SalesReportModel.CombinedRevenueRow> rows) { combinedList.setAll(rows); }
    private void applyProducts(List<SalesReportModel.ProductPerformanceRow> rows)      { productList.setAll(rows); }
    private void applyPayments(List<SalesReportModel.PaymentMethodRow> rows)           { paymentList.setAll(rows); }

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
            String color = progress >= 0.5 ? "#22c55e" : progress >= 0.3 ? "#f59e0b" : "#ef4444";
            gpMarginBar.setStyle("-fx-accent: " + color + ";");
        }

        if (gpProfit != null) {
            gpProfit.setStyle(gp.getGrossProfit() >= 0
                    ? "-fx-text-fill: #22c55e; -fx-font-weight: bold; -fx-font-size: 18px;"
                    : "-fx-text-fill: #ef4444; -fx-font-weight: bold; -fx-font-size: 18px;");
        }
    }

    private void applyResStatus(List<SalesReportModel.ReservationStatusRow> rows) { resStatusList.setAll(rows); }
    private void applyMonthlyTrend(List<SalesReportModel.MonthlyTrendRow> rows)   { /* charts only */ }

    private void updateCharts(SalesReportService.AllReportData data) {
        updateRevenueLineChart(data.monthlyTrend);
        updatePaymentPieChart(data.paymentMethods);
        updateBestSellerBarChart(data.productPerformance);
        updateResStatusPieChart(data.reservationStatus);
        updateRevenueSourcePieChart(data.summary);
    }

    private void updateRevenueLineChart(List<SalesReportModel.MonthlyTrendRow> rows) {
        if (revenueLineChart == null || rows == null) return;
        revenueLineChart.getData().clear();
        revenueLineChart.setAnimated(false);
        revenueLineChart.setCreateSymbols(true);
        revenueLineChart.setLegendVisible(true);

        XYChart.Series<String, Number> foodSeries  = new XYChart.Series<>(); foodSeries.setName("Food Revenue");
        XYChart.Series<String, Number> resSeries   = new XYChart.Series<>(); resSeries.setName("Reservation Revenue");
        XYChart.Series<String, Number> totalSeries = new XYChart.Series<>(); totalSeries.setName("Total Revenue");

        for (SalesReportModel.MonthlyTrendRow row : rows) {
            foodSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getFoodRevenue()));
            resSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getReservationRevenue()));
            totalSeries.getData().add(new XYChart.Data<>(row.getMonth(), row.getTotalRevenue()));
        }
        revenueLineChart.getData().addAll(foodSeries, resSeries, totalSeries);

        if (revenueLineChart.getYAxis() instanceof NumberAxis numAxis) {
            numAxis.setForceZeroInRange(true);
            numAxis.setTickLabelFormatter(new StringConverter<>() {
                @Override public String toString(Number v) { return "₱" + String.format("%,.0f", v.doubleValue()); }
                @Override public Number fromString(String s) { return 0; }
            });
        }
        if (revenueLineChart.getXAxis() instanceof CategoryAxis catAxis) {
            catAxis.setTickLabelRotation(-30);
        }

        revenueLineChart.applyCss();
        revenueLineChart.layout();

        styleLineSeries(foodSeries,  "#22c55e");
        styleLineSeries(resSeries,   "#f97316");
        styleLineSeries(totalSeries, "#60a5fa");
        styleAxisText(revenueLineChart.getXAxis());
        styleAxisText(revenueLineChart.getYAxis());
        styleChartLegend(revenueLineChart);
    }

    private void updateBestSellerBarChart(List<SalesReportModel.ProductPerformanceRow> rows) {
        if (bestSellerBarChart == null || rows == null) return;
        bestSellerBarChart.getData().clear();
        bestSellerBarChart.setAnimated(false);
        bestSellerBarChart.setLegendVisible(false);

        int limit = Math.min(10, rows.size());
        int maxQty = 0;
        for (int i = 0; i < limit; i++) {
            maxQty = Math.max(maxQty, rows.get(i).getQuantitySold());
        }

        if (bestSellerBarChart.getYAxis() instanceof NumberAxis yAxis) {
            double[] bounds = com.example.orderingsystem.Management.ManagementController
                    .computeQuantityAxisBounds(maxQty);
            yAxis.setAutoRanging(false);
            yAxis.setLowerBound(0);
            yAxis.setUpperBound(bounds[0]);
            yAxis.setTickUnit(bounds[1]);
            yAxis.setMinorTickVisible(false);
        }

        if (limit == 0) {
            styleAxisText(bestSellerBarChart.getXAxis());
            styleAxisText(bestSellerBarChart.getYAxis());
            return;
        }

        XYChart.Series<String, Number> series = new XYChart.Series<>();
        series.setName("Quantity Sold");
        for (int i = 0; i < limit; i++) {
            series.getData().add(new XYChart.Data<>(rows.get(i).getFoodName(), rows.get(i).getQuantitySold()));
        }
        bestSellerBarChart.getData().add(series);

        if (bestSellerBarChart.getXAxis() instanceof CategoryAxis catAxis) {
            catAxis.setTickLabelRotation(limit > 5 ? -35 : 0);
        }

        bestSellerBarChart.applyCss();
        bestSellerBarChart.layout();

        int idx = 0;
        for (XYChart.Data<String, Number> data : series.getData()) {
            if (data.getNode() != null) {
                String color = BAR_PALETTE[idx % BAR_PALETTE.length];
                data.getNode().setStyle("-fx-bar-fill: " + color + ";");
            }
            idx++;
        }

        styleAxisText(bestSellerBarChart.getXAxis());
        styleAxisText(bestSellerBarChart.getYAxis());
    }

    private void updatePaymentPieChart(List<SalesReportModel.PaymentMethodRow> rows) {
        if (paymentPieChart == null || rows == null) return;
        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();
        double total = rows.stream().mapToDouble(SalesReportModel.PaymentMethodRow::getRevenue).sum();
        for (SalesReportModel.PaymentMethodRow row : rows) {
            double pct = total > 0 ? (row.getRevenue() / total) * 100.0 : 0;
            slices.add(new PieChart.Data(
                    row.getPaymentMethod() + "  " + String.format("(%.0f%%)", pct),
                    row.getRevenue()));
        }
        paymentPieChart.setData(slices);
        paymentPieChart.setAnimated(false);
        paymentPieChart.setLegendVisible(true);
        paymentPieChart.setLabelsVisible(true);

        paymentPieChart.applyCss();
        paymentPieChart.layout();
        stylePieChart(paymentPieChart);
    }

    private void updateResStatusPieChart(List<SalesReportModel.ReservationStatusRow> rows) {
        if (resStatusPieChart == null || rows == null) return;
        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList();
        int total = rows.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        for (SalesReportModel.ReservationStatusRow row : rows) {
            double pct = total > 0 ? (row.getCount() * 100.0) / total : 0;
            slices.add(new PieChart.Data(
                    row.getStatus() + "  " + String.format("(%d, %.0f%%)", row.getCount(), pct),
                    row.getCount()));
        }
        resStatusPieChart.setData(slices);
        resStatusPieChart.setAnimated(false);
        resStatusPieChart.setLegendVisible(true);
        resStatusPieChart.setLabelsVisible(true);

        resStatusPieChart.applyCss();
        resStatusPieChart.layout();
        stylePieChart(resStatusPieChart);
    }

    private void updateRevenueSourcePieChart(SalesReportModel.DashboardSummary summary) {
        if (revenueSourcePieChart == null || summary == null) return;
        double total = summary.getOrderRevenue()
                + summary.getFoodReservationRevenue()
                + summary.getReservationRevenue();

        ObservableList<PieChart.Data> slices = FXCollections.observableArrayList(
                new PieChart.Data("Regular Orders  " + pctLabel(summary.getOrderRevenue(), total),
                        summary.getOrderRevenue()),
                new PieChart.Data("Food Reservations  " + pctLabel(summary.getFoodReservationRevenue(), total),
                        summary.getFoodReservationRevenue()),
                new PieChart.Data("Event Reservations  " + pctLabel(summary.getReservationRevenue(), total),
                        summary.getReservationRevenue())
        );
        revenueSourcePieChart.setData(slices);
        revenueSourcePieChart.setAnimated(false);
        revenueSourcePieChart.setLegendVisible(true);
        revenueSourcePieChart.setLabelsVisible(true);

        revenueSourcePieChart.applyCss();
        revenueSourcePieChart.layout();
        stylePieChart(revenueSourcePieChart);
    }

    private String pctLabel(double part, double total) {
        double pct = total > 0 ? (part / total) * 100.0 : 0;
        return String.format("(%.0f%%)", pct);
    }

    // ── Chart styling helpers ────────────────────────────────────────────────

    private void styleLineSeries(XYChart.Series<String, Number> series, String colorHex) {
        if (series.getNode() != null) {
            series.getNode().setStyle("-fx-stroke: " + colorHex + "; -fx-stroke-width: 3px;");
        }
        for (XYChart.Data<String, Number> d : series.getData()) {
            if (d.getNode() != null) {
                d.getNode().setStyle(
                        "-fx-background-color: " + colorHex + ", white; " +
                                "-fx-background-insets: 0, 2; " +
                                "-fx-background-radius: 5px;");
            }
        }
    }

    private void styleAxisText(Axis<?> axis) {
        if (axis == null) return;
        axis.setTickLabelFill(Color.web(AXIS_TEXT_COLOR));
        for (Node n : axis.lookupAll(".axis-label")) {
            n.setStyle("-fx-text-fill: " + AXIS_TEXT_COLOR + ";");
        }
    }

    private void styleChartLegend(XYChart<?, ?> chart) {
        for (Node n : chart.lookupAll(".chart-legend-item")) {
            n.setStyle("-fx-text-fill: " + LEGEND_TEXT_COLOR + ";");
        }
    }

    private void stylePieChart(PieChart chart) {
        for (Node n : chart.lookupAll(".chart-pie-label")) {
            n.setStyle("-fx-fill: " + PIE_LABEL_COLOR + "; -fx-font-size: 11px; -fx-font-weight: bold;");
        }
        for (Node n : chart.lookupAll(".chart-legend-item")) {
            n.setStyle("-fx-text-fill: " + LEGEND_TEXT_COLOR + ";");
        }
        for (PieChart.Data d : chart.getData()) {
            if (d.getNode() != null) {
                d.getNode().setStyle(d.getNode().getStyle() + "; -fx-border-color: #0f0f1a; -fx-border-width: 1px;");
            }
        }
    }


    @FXML
    private void handleExportCSV() {
        if (!hasData()) { showError("No data loaded. Please wait for the report to load first."); return; }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Sales Report (Excel CSV)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".csv");
        chooser.getExtensionFilters().clear();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));

        // Use a real window owner so the dialog behaves correctly
        javafx.stage.Window owner = (btnRefresh != null && btnRefresh.getScene() != null)
                ? btnRefresh.getScene().getWindow() : null;
        File file = chooser.showSaveDialog(owner);
        if (file == null) return;

        // Force .csv extension — prevent accidental .html collision
        if (!file.getName().toLowerCase().endsWith(".csv")) {
            file = new File(file.getParentFile(), file.getName() + ".csv");
        }

        final File finalFile = file;
        showLoading(true, "Generating CSV report...");

        Thread t = new Thread(() -> {
            try {
                File saved = csvExporter.exportToCSV(
                        cachedSummary, cachedOrders, cachedResSales,
                        cachedProducts, cachedIngredients, cachedPackaging,
                        cachedPayments, cachedGrossProfit, cachedMonthlyTrend,
                        cachedResStatus, cachedFoodResStatus,
                        currentStartDate, currentEndDate, finalFile);

                Platform.runLater(() -> {
                    showLoading(false, "");
                    showSuccess("CSV report saved to:\n" + saved.getAbsolutePath()
                            + "\n\nOpen in Excel → File → Open (don't double-click)");
                    // Do NOT auto-open — OS may open CSV with browser if HTML was exported nearby
                    // Uncomment below only if you want auto-open:
                    // try { java.awt.Desktop.getDesktop().open(saved); } catch (Exception ignored) {}
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showLoading(false, "");
                    showError("CSV export failed: " + ex.getMessage());
                    ex.printStackTrace();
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
        chooser.setTitle("Save Sales Report (HTML → Print to PDF)");
        chooser.setInitialFileName("SalesReport_" + currentStartDate + "_to_" + currentEndDate + ".html");
        chooser.getExtensionFilters().clear();
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("HTML Report (*.html)", "*.html"));
        chooser.setInitialDirectory(new File(System.getProperty("user.home")));

        javafx.stage.Window owner = (btnRefresh != null && btnRefresh.getScene() != null)
                ? btnRefresh.getScene().getWindow() : null;
        File file = chooser.showSaveDialog(owner);
        if (file == null) return;

        // Force .html extension — prevent overwriting a .csv by accident
        if (!file.getName().toLowerCase().endsWith(".html")) {
            file = new File(file.getParentFile(), file.getName() + ".html");
        }

        final File finalFile = file;
        showLoading(true, "Generating HTML report...");

        Thread t = new Thread(() -> {
            try {
                File saved = pdfExporter.exportToHTML(
                        cachedSummary, cachedOrders, cachedResSales,
                        cachedProducts, cachedIngredients, cachedPackaging,
                        cachedPayments, cachedGrossProfit, cachedResStatus,
                        cachedFoodResStatus,
                        cachedMonthlyTrend, currentStartDate, currentEndDate, finalFile);

                Platform.runLater(() -> {
                    showLoading(false, "");
                    showSuccess("HTML report saved!\n\nOpen in browser → Ctrl+P → Save as PDF\n\nFile: "
                            + saved.getAbsolutePath());
                    try { java.awt.Desktop.getDesktop().open(saved); } catch (Exception ignored) {}
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    showLoading(false, "");
                    showError("HTML export failed: " + ex.getMessage());
                    ex.printStackTrace();
                });
            }
        }, "SalesReport-ExportHTML");
        t.setDaemon(true);
        t.start();
    }

    private void showLoading(boolean show, String message) {
        if (loadingOverlay != null) { loadingOverlay.setVisible(show); loadingOverlay.setManaged(show); }
        if (lblLoading != null && message != null && !message.isEmpty()) lblLoading.setText(message);
        if (btnRefresh != null) btnRefresh.setDisable(show);
    }

    private void updateLastRefreshTime() {
        if (lblLastRefresh != null)
            lblLastRefresh.setText("Last refreshed: " + java.time.LocalTime.now().format(TIME_FMT));
    }

    private boolean hasData() { return cachedSummary != null; }
    private void setLabel(Label label, String text) { if (label != null) label.setText(text); }
    private String fmt(double val) { return String.format("₱%,.2f", val); }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Sales Report"); alert.setHeaderText("Error"); alert.setContentText(msg); alert.show();
    }

    private void showSuccess(String msg) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Export Successful"); alert.setHeaderText("Report Saved"); alert.setContentText(msg); alert.show();
    }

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
}