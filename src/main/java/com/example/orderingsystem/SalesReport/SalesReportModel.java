package com.example.orderingsystem.SalesReport;

import javafx.beans.property.*;

/**
 * SalesReportModel — JavaFX-observable data models for all Sales Report tables and charts.
 *
 * KEY CHANGES FROM ORIGINAL:
 * ─────────────────────────────────────────────────────────────────────────────
 * 1. DashboardSummary now has SEPARATE fields for:
 *    - Food Orders (regular orders table)
 *    - Food Reservations (type_of_reservation = 'Food')
 *    - Event Reservations (type_of_reservation != 'Food')
 *    - Combined Food Revenue = Orders + Food Reservations
 *    - Reservation Revenue = Event Reservations ONLY
 *
 * 2. New FoodReservationMetricsRow for Food Reservation status counters.
 * 3. New EventReservationMetricsRow for Event Reservation status counters.
 * 4. OrderSalesRow now covers both regular Orders AND Food Reservations combined.
 * 5. ReservationSalesRow covers Event Reservations ONLY.
 * 6. All JavaFX Properties preserved for TableView binding.
 * ─────────────────────────────────────────────────────────────────────────────
 */
public class SalesReportModel {

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 1 — Dashboard Summary KPI
    // ═══════════════════════════════════════════════════════════════════════

    public static class DashboardSummary {

        // ── Sales Today / Week / Month ──────────────────────────────────────
        // Includes: Completed Orders + Completed Food Reservations
        private double totalSalesToday;
        private double totalSalesWeek;
        private double totalSalesMonth;

        // ── Order Counts (Orders + Food Reservations) ───────────────────────
        // totalOrders = completed orders + completed food reservations
        // Does NOT include event reservations, pending, or cancelled
        private int totalOrders;
        private int pendingOrders;          // pending orders + pending food reservations
        private int completedOrders;        // completed orders + completed food reservations
        private int cancelledOrders;        // cancelled orders + cancelled food reservations

        // ── Reservation Totals (Event only) ────────────────────────────────
        private int  totalReservations;     // all event reservations in period
        private int  pendingReservations;   // pending event reservations
        private int  completedReservations; // completed event reservations
        private int  cancelledReservations; // cancelled event reservations

        // ── Food Reservation Counts (separate from orders) ─────────────────
        private int pendingFoodReservations;
        private int completedFoodReservations;
        private int cancelledFoodReservations;

        // ── Revenue ─────────────────────────────────────────────────────────
        // foodRevenue = orders revenue + food reservation revenue
        private double foodRevenue;
        // reservationRevenue = ONLY event reservation revenue
        private double reservationRevenue;
        // foodReservationRevenue = food reservation portion of foodRevenue
        private double foodReservationRevenue;
        // orderRevenue = regular orders portion of foodRevenue
        private double orderRevenue;
        // totalRevenue = foodRevenue + reservationRevenue
        private double totalRevenue;

        // ── Average ─────────────────────────────────────────────────────────
        private double averageOrderValue;

        // ── Getters / Setters ────────────────────────────────────────────────

        public double getTotalSalesToday()        { return totalSalesToday; }
        public void   setTotalSalesToday(double v){ totalSalesToday = v; }

        public double getTotalSalesWeek()         { return totalSalesWeek; }
        public void   setTotalSalesWeek(double v) { totalSalesWeek = v; }

        public double getTotalSalesMonth()        { return totalSalesMonth; }
        public void   setTotalSalesMonth(double v){ totalSalesMonth = v; }

        public int    getTotalOrders()            { return totalOrders; }
        public void   setTotalOrders(int v)       { totalOrders = v; }

        public int    getPendingOrders()          { return pendingOrders; }
        public void   setPendingOrders(int v)     { pendingOrders = v; }

        public int    getCompletedOrders()        { return completedOrders; }
        public void   setCompletedOrders(int v)   { completedOrders = v; }

        public int    getCancelledOrders()        { return cancelledOrders; }
        public void   setCancelledOrders(int v)   { cancelledOrders = v; }

        public int    getTotalReservations()      { return totalReservations; }
        public void   setTotalReservations(int v) { totalReservations = v; }

        public int    getPendingReservations()    { return pendingReservations; }
        public void   setPendingReservations(int v){ pendingReservations = v; }

        public int    getCompletedReservations()  { return completedReservations; }
        public void   setCompletedReservations(int v){ completedReservations = v; }

        public int    getCancelledReservations()  { return cancelledReservations; }
        public void   setCancelledReservations(int v){ cancelledReservations = v; }

        public int    getPendingFoodReservations()  { return pendingFoodReservations; }
        public void   setPendingFoodReservations(int v){ pendingFoodReservations = v; }

        public int    getCompletedFoodReservations(){ return completedFoodReservations; }
        public void   setCompletedFoodReservations(int v){ completedFoodReservations = v; }

        public int    getCancelledFoodReservations(){ return cancelledFoodReservations; }
        public void   setCancelledFoodReservations(int v){ cancelledFoodReservations = v; }

        public double getFoodRevenue()            { return foodRevenue; }
        public void   setFoodRevenue(double v)    { foodRevenue = v; }

        public double getReservationRevenue()     { return reservationRevenue; }
        public void   setReservationRevenue(double v){ reservationRevenue = v; }

        public double getFoodReservationRevenue() { return foodReservationRevenue; }
        public void   setFoodReservationRevenue(double v){ foodReservationRevenue = v; }

        public double getOrderRevenue()           { return orderRevenue; }
        public void   setOrderRevenue(double v)   { orderRevenue = v; }

        public double getTotalRevenue()           { return totalRevenue; }
        public void   setTotalRevenue(double v)   { totalRevenue = v; }

        public double getAverageOrderValue()      { return averageOrderValue; }
        public void   setAverageOrderValue(double v){ averageOrderValue = v; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 2 — Order Sales Row
    // Covers: Completed Orders + Completed Food Reservations (Orders tab)
    // ═══════════════════════════════════════════════════════════════════════

    public static class OrderSalesRow {
        private final StringProperty  date        = new SimpleStringProperty();
        private final IntegerProperty orderCount  = new SimpleIntegerProperty();
        private final DoubleProperty  revenue     = new SimpleDoubleProperty();
        // Breakdown columns for transparency
        private final IntegerProperty regularOrderCount = new SimpleIntegerProperty();
        private final IntegerProperty foodResCount      = new SimpleIntegerProperty();

        public OrderSalesRow(String date, int orderCount, double revenue,
                             int regularOrderCount, int foodResCount) {
            this.date.set(date);
            this.orderCount.set(orderCount);
            this.revenue.set(revenue);
            this.regularOrderCount.set(regularOrderCount);
            this.foodResCount.set(foodResCount);
        }

        public String  getDate()                   { return date.get(); }
        public StringProperty dateProperty()       { return date; }

        public int     getOrderCount()             { return orderCount.get(); }
        public IntegerProperty orderCountProperty(){ return orderCount; }

        public double  getRevenue()                { return revenue.get(); }
        public DoubleProperty revenueProperty()    { return revenue; }

        public int     getRegularOrderCount()      { return regularOrderCount.get(); }
        public IntegerProperty regularOrderCountProperty(){ return regularOrderCount; }

        public int     getFoodResCount()           { return foodResCount.get(); }
        public IntegerProperty foodResCountProperty(){ return foodResCount; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 3 — Reservation Sales Row
    // Covers: Event Reservations ONLY (Reservation tab)
    // ═══════════════════════════════════════════════════════════════════════

    public static class ReservationSalesRow {
        private final StringProperty  packageName = new SimpleStringProperty();
        private final IntegerProperty bookings    = new SimpleIntegerProperty();
        private final DoubleProperty  revenue     = new SimpleDoubleProperty();

        public ReservationSalesRow(String packageName, int bookings, double revenue) {
            this.packageName.set(packageName);
            this.bookings.set(bookings);
            this.revenue.set(revenue);
        }

        public String  getPackageName()               { return packageName.get(); }
        public StringProperty packageNameProperty()   { return packageName; }

        public int     getBookings()                  { return bookings.get(); }
        public IntegerProperty bookingsProperty()     { return bookings; }

        public double  getRevenue()                   { return revenue.get(); }
        public DoubleProperty revenueProperty()       { return revenue; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 4 — Combined Revenue Row
    // Shows breakdown: Orders | Food Reservations | Event Reservations | TOTAL
    // ═══════════════════════════════════════════════════════════════════════

    public static class CombinedRevenueRow {
        private final StringProperty source  = new SimpleStringProperty();
        private final DoubleProperty revenue = new SimpleDoubleProperty();

        public CombinedRevenueRow(String source, double revenue) {
            this.source.set(source);
            this.revenue.set(revenue);
        }

        public String  getSource()              { return source.get(); }
        public StringProperty sourceProperty()  { return source; }

        public double  getRevenue()             { return revenue.get(); }
        public DoubleProperty revenueProperty() { return revenue; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 5 — Product Performance Row
    // ═══════════════════════════════════════════════════════════════════════

    public static class ProductPerformanceRow {
        private final StringProperty  foodName     = new SimpleStringProperty();
        private final IntegerProperty quantitySold = new SimpleIntegerProperty();
        private final DoubleProperty  revenue      = new SimpleDoubleProperty();

        public ProductPerformanceRow(String foodName, int quantitySold, double revenue) {
            this.foodName.set(foodName);
            this.quantitySold.set(quantitySold);
            this.revenue.set(revenue);
        }

        public String  getFoodName()                  { return foodName.get(); }
        public StringProperty foodNameProperty()      { return foodName; }

        public int     getQuantitySold()              { return quantitySold.get(); }
        public IntegerProperty quantitySoldProperty() { return quantitySold; }

        public double  getRevenue()                   { return revenue.get(); }
        public DoubleProperty revenueProperty()       { return revenue; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 6 — Payment Method Row
    // ═══════════════════════════════════════════════════════════════════════

    public static class PaymentMethodRow {
        private final StringProperty  paymentMethod = new SimpleStringProperty();
        private final DoubleProperty  revenue       = new SimpleDoubleProperty();
        private final IntegerProperty count         = new SimpleIntegerProperty();

        public PaymentMethodRow(String paymentMethod, double revenue, int count) {
            this.paymentMethod.set(paymentMethod);
            this.revenue.set(revenue);
            this.count.set(count);
        }

        public String  getPaymentMethod()               { return paymentMethod.get(); }
        public StringProperty paymentMethodProperty()   { return paymentMethod; }

        public double  getRevenue()                     { return revenue.get(); }
        public DoubleProperty revenueProperty()         { return revenue; }

        public int     getCount()                       { return count.get(); }
        public IntegerProperty countProperty()          { return count; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 7 — Ingredient Cost Row
    // ═══════════════════════════════════════════════════════════════════════

    public static class IngredientCostRow {
        private final StringProperty ingredient   = new SimpleStringProperty();
        private final DoubleProperty usedQuantity = new SimpleDoubleProperty();
        private final StringProperty unit         = new SimpleStringProperty();
        private final DoubleProperty cost         = new SimpleDoubleProperty();

        public IngredientCostRow(String ingredient, double usedQuantity, String unit, double cost) {
            this.ingredient.set(ingredient);
            this.usedQuantity.set(usedQuantity);
            this.unit.set(unit);
            this.cost.set(cost);
        }

        public String  getIngredient()               { return ingredient.get(); }
        public StringProperty ingredientProperty()   { return ingredient; }

        public double  getUsedQuantity()             { return usedQuantity.get(); }
        public DoubleProperty usedQuantityProperty() { return usedQuantity; }

        public String  getUnit()                     { return unit.get(); }
        public StringProperty unitProperty()         { return unit; }

        public double  getCost()                     { return cost.get(); }
        public DoubleProperty costProperty()         { return cost; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 8 — Packaging Cost Row
    // ═══════════════════════════════════════════════════════════════════════

    public static class PackagingCostRow {
        private final StringProperty packagingItem = new SimpleStringProperty();
        private final DoubleProperty usedQuantity  = new SimpleDoubleProperty();
        private final StringProperty unit          = new SimpleStringProperty();
        private final DoubleProperty cost          = new SimpleDoubleProperty();

        public PackagingCostRow(String packagingItem, double usedQuantity, String unit, double cost) {
            this.packagingItem.set(packagingItem);
            this.usedQuantity.set(usedQuantity);
            this.unit.set(unit);
            this.cost.set(cost);
        }

        public String  getPackagingItem()                { return packagingItem.get(); }
        public StringProperty packagingItemProperty()    { return packagingItem; }

        public double  getUsedQuantity()                 { return usedQuantity.get(); }
        public DoubleProperty usedQuantityProperty()     { return usedQuantity; }

        public String  getUnit()                         { return unit.get(); }
        public StringProperty unitProperty()             { return unit; }

        public double  getCost()                         { return cost.get(); }
        public DoubleProperty costProperty()             { return cost; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 9 — Gross Profit
    // ═══════════════════════════════════════════════════════════════════════

    public static class GrossProfit {
        private double revenue;          // food orders + food reservations
        private double ingredientCost;
        private double packagingCost;
        private double grossProfit;
        private double grossMarginPercent;

        public double getRevenue()                 { return revenue; }
        public void   setRevenue(double v)         { revenue = v; }

        public double getIngredientCost()          { return ingredientCost; }
        public void   setIngredientCost(double v)  { ingredientCost = v; }

        public double getPackagingCost()           { return packagingCost; }
        public void   setPackagingCost(double v)   { packagingCost = v; }

        public double getGrossProfit()             { return grossProfit; }
        public void   setGrossProfit(double v)     { grossProfit = v; }

        public double getGrossMarginPercent()          { return grossMarginPercent; }
        public void   setGrossMarginPercent(double v)  { grossMarginPercent = v; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 10 — Reservation Status Row
    // Used for BOTH Food and Event reservation status breakdowns
    // ═══════════════════════════════════════════════════════════════════════

    public static class ReservationStatusRow {
        private final StringProperty  status = new SimpleStringProperty();
        private final IntegerProperty count  = new SimpleIntegerProperty();

        public ReservationStatusRow(String status, int count) {
            this.status.set(status);
            this.count.set(count);
        }

        public String  getStatus()               { return status.get(); }
        public StringProperty statusProperty()   { return status; }

        public int     getCount()                { return count.get(); }
        public IntegerProperty countProperty()   { return count; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 11 — Monthly Trend Row (last 12 months)
    // ═══════════════════════════════════════════════════════════════════════

    public static class MonthlyTrendRow {
        private final StringProperty month                   = new SimpleStringProperty();
        private final DoubleProperty orderRevenue            = new SimpleDoubleProperty();
        private final DoubleProperty foodReservationRevenue  = new SimpleDoubleProperty();
        private final DoubleProperty eventReservationRevenue = new SimpleDoubleProperty();
        private final DoubleProperty totalRevenue            = new SimpleDoubleProperty();

        // Legacy alias kept for existing chart code compatibility
        public MonthlyTrendRow(String month, double foodRevenue, double reservationRevenue) {
            this.month.set(month);
            this.orderRevenue.set(foodRevenue);
            this.foodReservationRevenue.set(0);
            this.eventReservationRevenue.set(reservationRevenue);
            this.totalRevenue.set(foodRevenue + reservationRevenue);
        }

        // Full constructor
        public MonthlyTrendRow(String month, double orderRevenue,
                               double foodResRevenue, double eventResRevenue) {
            this.month.set(month);
            this.orderRevenue.set(orderRevenue);
            this.foodReservationRevenue.set(foodResRevenue);
            this.eventReservationRevenue.set(eventResRevenue);
            this.totalRevenue.set(orderRevenue + foodResRevenue + eventResRevenue);
        }

        public String  getMonth()                              { return month.get(); }
        public StringProperty monthProperty()                  { return month; }

        // Legacy alias used by original chart code
        public double  getFoodRevenue()                        { return orderRevenue.get() + foodReservationRevenue.get(); }

        public double  getOrderRevenue()                       { return orderRevenue.get(); }
        public DoubleProperty orderRevenueProperty()           { return orderRevenue; }

        public double  getFoodReservationRevenue()             { return foodReservationRevenue.get(); }
        public DoubleProperty foodReservationRevenueProperty() { return foodReservationRevenue; }

        // Legacy alias
        public double  getReservationRevenue()                 { return eventReservationRevenue.get(); }

        public double  getEventReservationRevenue()            { return eventReservationRevenue.get(); }
        public DoubleProperty eventReservationRevenueProperty(){ return eventReservationRevenue; }

        public double  getTotalRevenue()                       { return totalRevenue.get(); }
        public DoubleProperty totalRevenueProperty()           { return totalRevenue; }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // SECTION 12 — Date Range Filter
    // ═══════════════════════════════════════════════════════════════════════

    public enum DateRangeType { TODAY, THIS_WEEK, THIS_MONTH, CUSTOM }

    public static class DateRange {
        public DateRangeType type;
        public java.time.LocalDate startDate;
        public java.time.LocalDate endDate;

        public DateRange(DateRangeType type,
                         java.time.LocalDate start,
                         java.time.LocalDate end) {
            this.type      = type;
            this.startDate = start;
            this.endDate   = end;
        }
    }
}