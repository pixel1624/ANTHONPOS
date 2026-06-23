package com.example.orderingsystem.SalesReport;

import javafx.beans.property.*;

/**
 * SalesReportModel — JavaFX-observable data models for all Sales Report tables and charts.
 * Uses JavaFX Properties so TableViews auto-refresh when data changes.
 */
public class SalesReportModel {

    // ═══════════════════════════════════════════════════════════
    // Dashboard Summary KPI
    // ═══════════════════════════════════════════════════════════
    public static class DashboardSummary {
        private double totalSalesToday;
        private double totalSalesWeek;
        private double totalSalesMonth;
        private int    totalOrders;
        private int    totalReservations;
        private double averageOrderValue;
        private int    pendingOrders;
        private int    completedOrders;
        private int    cancelledOrders;
        private double reservationRevenue;
        private double foodRevenue;
        private double totalRevenue;

        public double getTotalSalesToday()      { return totalSalesToday; }
        public void   setTotalSalesToday(double v)  { totalSalesToday = v; }

        public double getTotalSalesWeek()       { return totalSalesWeek; }
        public void   setTotalSalesWeek(double v)   { totalSalesWeek = v; }

        public double getTotalSalesMonth()      { return totalSalesMonth; }
        public void   setTotalSalesMonth(double v)  { totalSalesMonth = v; }

        public int    getTotalOrders()          { return totalOrders; }
        public void   setTotalOrders(int v)     { totalOrders = v; }

        public int    getTotalReservations()    { return totalReservations; }
        public void   setTotalReservations(int v)   { totalReservations = v; }

        public double getAverageOrderValue()    { return averageOrderValue; }
        public void   setAverageOrderValue(double v) { averageOrderValue = v; }

        public int    getPendingOrders()        { return pendingOrders; }
        public void   setPendingOrders(int v)   { pendingOrders = v; }

        public int    getCompletedOrders()      { return completedOrders; }
        public void   setCompletedOrders(int v) { completedOrders = v; }

        public int    getCancelledOrders()      { return cancelledOrders; }
        public void   setCancelledOrders(int v) { cancelledOrders = v; }

        public double getReservationRevenue()   { return reservationRevenue; }
        public void   setReservationRevenue(double v) { reservationRevenue = v; }

        public double getFoodRevenue()          { return foodRevenue; }
        public void   setFoodRevenue(double v)  { foodRevenue = v; }

        public double getTotalRevenue()         { return totalRevenue; }
        public void   setTotalRevenue(double v) { totalRevenue = v; }
    }

    // ═══════════════════════════════════════════════════════════
    // Order Sales Row (Section 3)
    // ═══════════════════════════════════════════════════════════
    public static class OrderSalesRow {
        private final StringProperty  date        = new SimpleStringProperty();
        private final IntegerProperty orderCount  = new SimpleIntegerProperty();
        private final DoubleProperty  revenue     = new SimpleDoubleProperty();

        public OrderSalesRow(String date, int orderCount, double revenue) {
            this.date.set(date);
            this.orderCount.set(orderCount);
            this.revenue.set(revenue);
        }

        public String  getDate()                  { return date.get(); }
        public StringProperty dateProperty()      { return date; }

        public int     getOrderCount()            { return orderCount.get(); }
        public IntegerProperty orderCountProperty() { return orderCount; }

        public double  getRevenue()               { return revenue.get(); }
        public DoubleProperty revenueProperty()   { return revenue; }
    }

    // ═══════════════════════════════════════════════════════════
    // Reservation Sales Row (Section 4)
    // ═══════════════════════════════════════════════════════════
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

    // ═══════════════════════════════════════════════════════════
    // Combined Revenue Row (Section 5)
    // ═══════════════════════════════════════════════════════════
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

    // ═══════════════════════════════════════════════════════════
    // Product Performance Row (Section 6)
    // ═══════════════════════════════════════════════════════════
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

    // ═══════════════════════════════════════════════════════════
    // Payment Method Row (Section 8)
    // ═══════════════════════════════════════════════════════════
    public static class PaymentMethodRow {
        private final StringProperty paymentMethod = new SimpleStringProperty();
        private final DoubleProperty revenue       = new SimpleDoubleProperty();
        private final IntegerProperty count        = new SimpleIntegerProperty();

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

    // ═══════════════════════════════════════════════════════════
    // Ingredient Cost Row (Section 9)
    // ═══════════════════════════════════════════════════════════
    public static class IngredientCostRow {
        private final StringProperty ingredient    = new SimpleStringProperty();
        private final DoubleProperty usedQuantity  = new SimpleDoubleProperty();
        private final StringProperty unit          = new SimpleStringProperty();
        private final DoubleProperty cost          = new SimpleDoubleProperty();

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

    // ═══════════════════════════════════════════════════════════
    // Packaging Cost Row (Section 10)
    // ═══════════════════════════════════════════════════════════
    public static class PackagingCostRow {
        private final StringProperty packagingItem  = new SimpleStringProperty();
        private final DoubleProperty usedQuantity   = new SimpleDoubleProperty();
        private final StringProperty unit           = new SimpleStringProperty();
        private final DoubleProperty cost           = new SimpleDoubleProperty();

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

    // ═══════════════════════════════════════════════════════════
    // Gross Profit (Section 11)
    // ═══════════════════════════════════════════════════════════
    public static class GrossProfit {
        private double revenue;
        private double ingredientCost;
        private double packagingCost;
        private double grossProfit;
        private double grossMarginPercent;

        public double getRevenue()           { return revenue; }
        public void   setRevenue(double v)   { revenue = v; }

        public double getIngredientCost()           { return ingredientCost; }
        public void   setIngredientCost(double v)   { ingredientCost = v; }

        public double getPackagingCost()            { return packagingCost; }
        public void   setPackagingCost(double v)    { packagingCost = v; }

        public double getGrossProfit()              { return grossProfit; }
        public void   setGrossProfit(double v)      { grossProfit = v; }

        public double getGrossMarginPercent()           { return grossMarginPercent; }
        public void   setGrossMarginPercent(double v)   { grossMarginPercent = v; }
    }

    // ═══════════════════════════════════════════════════════════
    // Reservation Status Row (Section 12)
    // ═══════════════════════════════════════════════════════════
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

    // ═══════════════════════════════════════════════════════════
    // Monthly Trend Row (Section 13)
    // ═══════════════════════════════════════════════════════════
    public static class MonthlyTrendRow {
        private final StringProperty month              = new SimpleStringProperty();
        private final DoubleProperty foodRevenue        = new SimpleDoubleProperty();
        private final DoubleProperty reservationRevenue = new SimpleDoubleProperty();
        private final DoubleProperty totalRevenue       = new SimpleDoubleProperty();

        public MonthlyTrendRow(String month, double foodRevenue, double reservationRevenue) {
            this.month.set(month);
            this.foodRevenue.set(foodRevenue);
            this.reservationRevenue.set(reservationRevenue);
            this.totalRevenue.set(foodRevenue + reservationRevenue);
        }

        public String  getMonth()                      { return month.get(); }
        public StringProperty monthProperty()          { return month; }

        public double  getFoodRevenue()                { return foodRevenue.get(); }
        public DoubleProperty foodRevenueProperty()    { return foodRevenue; }

        public double  getReservationRevenue()            { return reservationRevenue.get(); }
        public DoubleProperty reservationRevenueProperty() { return reservationRevenue; }

        public double  getTotalRevenue()               { return totalRevenue.get(); }
        public DoubleProperty totalRevenueProperty()   { return totalRevenue; }
    }

    // ═══════════════════════════════════════════════════════════
    // Date Range Filter
    // ═══════════════════════════════════════════════════════════
    public enum DateRangeType { TODAY, THIS_WEEK, THIS_MONTH, CUSTOM }

    public static class DateRange {
        public DateRangeType type;
        public java.time.LocalDate startDate;
        public java.time.LocalDate endDate;

        public DateRange(DateRangeType type, java.time.LocalDate start, java.time.LocalDate end) {
            this.type = type;
            this.startDate = start;
            this.endDate = end;
        }
    }
}