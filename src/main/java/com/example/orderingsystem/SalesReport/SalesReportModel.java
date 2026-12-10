package com.example.orderingsystem.SalesReport;

import javafx.beans.property.*;

public class SalesReportModel {

    public static class DashboardSummary {

        private double totalSalesToday;
        private double totalSalesWeek;
        private double totalSalesMonth;

        private int totalOrders;
        private int pendingOrders;
        private int completedOrders;
        private int cancelledOrders;

        private int  totalReservations;
        private int  pendingReservations;
        private int  completedReservations;
        private int  cancelledReservations;

        private int pendingFoodReservations;
        private int completedFoodReservations;
        private int cancelledFoodReservations;

        private double foodRevenue;
        private double reservationRevenue;
        private double foodReservationRevenue;
        private double orderRevenue;
        private double totalRevenue;
        private double averageOrderValue;

        private int allTimePendingTotal;
        private int allTimeCompletedTotal;
        private int allTimeCancelledTotal;

        private int rawOrderPending;
        private int rawOrderCompleted;
        private int rawOrderCancelled;

        private int periodRegularOrderTotal;
        private int periodFoodResTotal;
        private int periodEventResTotal;

        public double getTotalSalesToday()         { return totalSalesToday; }
        public void   setTotalSalesToday(double v) { totalSalesToday = v; }

        public double getTotalSalesWeek()          { return totalSalesWeek; }
        public void   setTotalSalesWeek(double v)  { totalSalesWeek = v; }

        public double getTotalSalesMonth()         { return totalSalesMonth; }
        public void   setTotalSalesMonth(double v) { totalSalesMonth = v; }

        public int    getTotalOrders()             { return totalOrders; }
        public void   setTotalOrders(int v)        { totalOrders = v; }

        public int    getPendingOrders()           { return pendingOrders; }
        public void   setPendingOrders(int v)      { pendingOrders = v; }

        public int    getCompletedOrders()         { return completedOrders; }
        public void   setCompletedOrders(int v)    { completedOrders = v; }

        public int    getCancelledOrders()         { return cancelledOrders; }
        public void   setCancelledOrders(int v)    { cancelledOrders = v; }

        public int    getTotalReservations()       { return totalReservations; }
        public void   setTotalReservations(int v)  { totalReservations = v; }

        public int    getPendingReservations()     { return pendingReservations; }
        public void   setPendingReservations(int v){ pendingReservations = v; }

        public int    getCompletedReservations()   { return completedReservations; }
        public void   setCompletedReservations(int v){ completedReservations = v; }

        public int    getCancelledReservations()   { return cancelledReservations; }
        public void   setCancelledReservations(int v){ cancelledReservations = v; }

        public int    getPendingFoodReservations()    { return pendingFoodReservations; }
        public void   setPendingFoodReservations(int v){ pendingFoodReservations = v; }

        public int    getCompletedFoodReservations()  { return completedFoodReservations; }
        public void   setCompletedFoodReservations(int v){ completedFoodReservations = v; }

        public int    getCancelledFoodReservations()  { return cancelledFoodReservations; }
        public void   setCancelledFoodReservations(int v){ cancelledFoodReservations = v; }

        public double getFoodRevenue()             { return foodRevenue; }
        public void   setFoodRevenue(double v)     { foodRevenue = v; }

        public double getReservationRevenue()      { return reservationRevenue; }
        public void   setReservationRevenue(double v){ reservationRevenue = v; }

        public double getFoodReservationRevenue()  { return foodReservationRevenue; }
        public void   setFoodReservationRevenue(double v){ foodReservationRevenue = v; }

        public double getOrderRevenue()            { return orderRevenue; }
        public void   setOrderRevenue(double v)    { orderRevenue = v; }

        public double getTotalRevenue()            { return totalRevenue; }
        public void   setTotalRevenue(double v)    { totalRevenue = v; }

        public double getAverageOrderValue()       { return averageOrderValue; }
        public void   setAverageOrderValue(double v){ averageOrderValue = v; }

        public int    getAllTimePendingTotal()      { return allTimePendingTotal; }
        public void   setAllTimePendingTotal(int v){ allTimePendingTotal = v; }

        public int    getAllTimeCompletedTotal()    { return allTimeCompletedTotal; }
        public void   setAllTimeCompletedTotal(int v){ allTimeCompletedTotal = v; }

        public int    getAllTimeCancelledTotal()    { return allTimeCancelledTotal; }
        public void   setAllTimeCancelledTotal(int v){ allTimeCancelledTotal = v; }

        public int    getRawOrderPending()         { return rawOrderPending; }
        public void   setRawOrderPending(int v)    { rawOrderPending = v; }

        public int    getRawOrderCompleted()       { return rawOrderCompleted; }
        public void   setRawOrderCompleted(int v)  { rawOrderCompleted = v; }

        public int    getRawOrderCancelled()       { return rawOrderCancelled; }
        public void   setRawOrderCancelled(int v)  { rawOrderCancelled = v; }

        public int    getPeriodRegularOrderTotal()      { return periodRegularOrderTotal; }
        public void   setPeriodRegularOrderTotal(int v) { periodRegularOrderTotal = v; }

        public int    getPeriodFoodResTotal()           { return periodFoodResTotal; }
        public void   setPeriodFoodResTotal(int v)      { periodFoodResTotal = v; }

        public int    getPeriodEventResTotal()          { return periodEventResTotal; }
        public void   setPeriodEventResTotal(int v)     { periodEventResTotal = v; }
    }

    public static class OrderSalesRow {
        private final StringProperty  date        = new SimpleStringProperty();
        private final IntegerProperty orderCount  = new SimpleIntegerProperty();
        private final DoubleProperty  revenue     = new SimpleDoubleProperty();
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

        public String  getDate()                    { return date.get(); }
        public StringProperty dateProperty()        { return date; }
        public int     getOrderCount()              { return orderCount.get(); }
        public IntegerProperty orderCountProperty() { return orderCount; }
        public double  getRevenue()                 { return revenue.get(); }
        public DoubleProperty revenueProperty()     { return revenue; }
        public int     getRegularOrderCount()       { return regularOrderCount.get(); }
        public IntegerProperty regularOrderCountProperty(){ return regularOrderCount; }
        public int     getFoodResCount()            { return foodResCount.get(); }
        public IntegerProperty foodResCountProperty(){ return foodResCount; }
    }

    public static class ReservationSalesRow {
        private final StringProperty  packageName = new SimpleStringProperty();
        private final IntegerProperty bookings    = new SimpleIntegerProperty();
        private final DoubleProperty  revenue     = new SimpleDoubleProperty();

        public ReservationSalesRow(String packageName, int bookings, double revenue) {
            this.packageName.set(packageName);
            this.bookings.set(bookings);
            this.revenue.set(revenue);
        }

        public String  getPackageName()              { return packageName.get(); }
        public StringProperty packageNameProperty()  { return packageName; }
        public int     getBookings()                 { return bookings.get(); }
        public IntegerProperty bookingsProperty()    { return bookings; }
        public double  getRevenue()                  { return revenue.get(); }
        public DoubleProperty revenueProperty()      { return revenue; }
    }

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

    public static class PaymentMethodRow {
        private final StringProperty  paymentMethod = new SimpleStringProperty();
        private final DoubleProperty  revenue       = new SimpleDoubleProperty();
        private final IntegerProperty count         = new SimpleIntegerProperty();

        public PaymentMethodRow(String paymentMethod, double revenue, int count) {
            this.paymentMethod.set(paymentMethod);
            this.revenue.set(revenue);
            this.count.set(count);
        }

        public String  getPaymentMethod()             { return paymentMethod.get(); }
        public StringProperty paymentMethodProperty() { return paymentMethod; }
        public double  getRevenue()                   { return revenue.get(); }
        public DoubleProperty revenueProperty()       { return revenue; }
        public int     getCount()                     { return count.get(); }
        public IntegerProperty countProperty()        { return count; }
    }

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

    // ── UPDATED GrossProfit — now tracks food revenue and event revenue separately ──
    public static class GrossProfit {
        private double foodRevenue;           // Orders + Food Reservations (cost-bearing)
        private double eventReservationRevenue; // Event Reservations (no ingredient/packaging cost)
        private double ingredientCost;
        private double packagingCost;
        private double grossProfit;           // foodRevenue - ingredientCost - packagingCost
        private double grossMarginPercent;    // based on foodRevenue only
        private double totalIncomeWithEvents; // foodRevenue + eventReservationRevenue

        // Legacy alias kept for backward compat
        public double getRevenue()                { return foodRevenue; }
        public void   setRevenue(double v)        { foodRevenue = v; }

        public double getFoodRevenue()            { return foodRevenue; }
        public void   setFoodRevenue(double v)    { foodRevenue = v; }

        public double getEventReservationRevenue()         { return eventReservationRevenue; }
        public void   setEventReservationRevenue(double v) { eventReservationRevenue = v; }

        public double getIngredientCost()         { return ingredientCost; }
        public void   setIngredientCost(double v) { ingredientCost = v; }

        public double getPackagingCost()          { return packagingCost; }
        public void   setPackagingCost(double v)  { packagingCost = v; }

        public double getGrossProfit()            { return grossProfit; }
        public void   setGrossProfit(double v)    { grossProfit = v; }

        public double getGrossMarginPercent()         { return grossMarginPercent; }
        public void   setGrossMarginPercent(double v) { grossMarginPercent = v; }

        public double getTotalIncomeWithEvents()         { return totalIncomeWithEvents; }
        public void   setTotalIncomeWithEvents(double v) { totalIncomeWithEvents = v; }
    }

    public static class ReservationStatusRow {
        private final StringProperty  status = new SimpleStringProperty();
        private final IntegerProperty count  = new SimpleIntegerProperty();

        public ReservationStatusRow(String status, int count) {
            this.status.set(status);
            this.count.set(count);
        }

        public String  getStatus()             { return status.get(); }
        public StringProperty statusProperty() { return status; }
        public int     getCount()              { return count.get(); }
        public IntegerProperty countProperty() { return count; }
    }

    public static class MonthlyTrendRow {
        private final StringProperty month                   = new SimpleStringProperty();
        private final DoubleProperty orderRevenue            = new SimpleDoubleProperty();
        private final DoubleProperty foodReservationRevenue  = new SimpleDoubleProperty();
        private final DoubleProperty eventReservationRevenue = new SimpleDoubleProperty();
        private final DoubleProperty totalRevenue            = new SimpleDoubleProperty();

        public MonthlyTrendRow(String month, double foodRevenue, double reservationRevenue) {
            this.month.set(month);
            this.orderRevenue.set(foodRevenue);
            this.foodReservationRevenue.set(0);
            this.eventReservationRevenue.set(reservationRevenue);
            this.totalRevenue.set(foodRevenue + reservationRevenue);
        }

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
        public double  getFoodRevenue()                        { return orderRevenue.get() + foodReservationRevenue.get(); }
        public double  getOrderRevenue()                       { return orderRevenue.get(); }
        public DoubleProperty orderRevenueProperty()           { return orderRevenue; }
        public double  getFoodReservationRevenue()             { return foodReservationRevenue.get(); }
        public DoubleProperty foodReservationRevenueProperty() { return foodReservationRevenue; }
        public double  getReservationRevenue()                 { return eventReservationRevenue.get(); }
        public double  getEventReservationRevenue()            { return eventReservationRevenue.get(); }
        public DoubleProperty eventReservationRevenueProperty(){ return eventReservationRevenue; }
        public double  getTotalRevenue()                       { return totalRevenue.get(); }
        public DoubleProperty totalRevenueProperty()           { return totalRevenue; }
    }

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