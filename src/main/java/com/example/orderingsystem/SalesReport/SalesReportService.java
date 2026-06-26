package com.example.orderingsystem.SalesReport;

import javafx.application.Platform;
import javafx.concurrent.Task;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * SalesReportService — Async data loading service for the Sales Report.
 *
 * All DB queries run on background threads via the shared EXECUTOR pool.
 * Results are delivered to the JavaFX thread (via Task callbacks) so the
 * UI never freezes during heavy data loads.
 *
 * KEY CHANGES:
 * - AllReportData now includes foodReservationStatus (separate from event status)
 * - loadAllReports() fetches both Food and Event reservation status separately
 * - All other public methods preserved with same signatures
 */
public class SalesReportService {

    private static final ExecutorService EXECUTOR =
            Executors.newFixedThreadPool(3, r -> {
                Thread t = new Thread(r, "SalesReport-Worker");
                t.setDaemon(true);
                return t;
            });

    private final SalesReportDAO dao = new SalesReportDAO();

    // ── Generic async helper ──────────────────────────────────────────────

    @FunctionalInterface
    private interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    private <T> void runAsync(
            ThrowingSupplier<T> work,
            Consumer<T> onSuccess,
            Consumer<Exception> onError) {

        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return work.get(); }
        };
        task.setOnSucceeded(e -> onSuccess.accept(task.getValue()));
        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            Platform.runLater(() -> onError.accept(
                    ex instanceof Exception exc ? exc : new RuntimeException(ex)));
        });
        EXECUTOR.submit(task);
    }

    // ── Public single-section loaders ─────────────────────────────────────

    public void loadDashboardSummary(
            LocalDate start, LocalDate end,
            Consumer<SalesReportModel.DashboardSummary> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getDashboardSummary(start, end), onSuccess, onError);
    }

    public void loadOrderSales(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.OrderSalesRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getOrderSalesReport(start, end), onSuccess, onError);
    }

    public void loadReservationSales(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.ReservationSalesRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getReservationSalesReport(start, end), onSuccess, onError);
    }

    public void loadCombinedRevenue(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.CombinedRevenueRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getCombinedRevenue(start, end), onSuccess, onError);
    }

    public void loadProductPerformance(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.ProductPerformanceRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getProductPerformance(start, end), onSuccess, onError);
    }

    public void loadPaymentMethods(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.PaymentMethodRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getPaymentMethodReport(start, end), onSuccess, onError);
    }

    public void loadIngredientCosts(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.IngredientCostRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getIngredientCostReport(start, end), onSuccess, onError);
    }

    public void loadPackagingCosts(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.PackagingCostRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getPackagingCostReport(start, end), onSuccess, onError);
    }

    public void loadGrossProfit(
            LocalDate start, LocalDate end,
            Consumer<SalesReportModel.GrossProfit> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getGrossProfit(start, end), onSuccess, onError);
    }

    public void loadReservationStatus(
            LocalDate start, LocalDate end,
            Consumer<List<SalesReportModel.ReservationStatusRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getReservationStatusReport(start, end), onSuccess, onError);
    }

    public void loadMonthlyTrend(
            Consumer<List<SalesReportModel.MonthlyTrendRow>> onSuccess,
            Consumer<Exception> onError) {
        runAsync(() -> dao.getMonthlyTrendReport(), onSuccess, onError);
    }

    // ── Full parallel load ────────────────────────────────────────────────

    /**
     * Loads ALL report sections in a single background task.
     * onComplete is delivered on the JavaFX thread.
     */
    public void loadAllReports(
            LocalDate start, LocalDate end,
            AllReportData.Callback callback,
            Consumer<Exception> onError) {

        runAsync(() -> {
            AllReportData data = new AllReportData();
            data.summary                = dao.getDashboardSummary(start, end);
            data.orderSales             = dao.getOrderSalesReport(start, end);
            data.reservationSales       = dao.getReservationSalesReport(start, end);
            data.combinedRevenue        = dao.getCombinedRevenue(start, end);
            data.productPerformance     = dao.getProductPerformance(start, end);
            data.paymentMethods         = dao.getPaymentMethodReport(start, end);
            data.ingredientCosts        = dao.getIngredientCostReport(start, end);
            data.packagingCosts         = dao.getPackagingCostReport(start, end);
            data.grossProfit            = dao.getGrossProfit(start, end);
            data.reservationStatus      = dao.getReservationStatusReport(start, end);
            data.foodReservationStatus  = dao.getFoodReservationStatusReport(start, end);
            data.monthlyTrend           = dao.getMonthlyTrendReport();
            return data;
        }, data -> callback.onComplete(data), onError);
    }

    // ── AllReportData container ───────────────────────────────────────────

    public static class AllReportData {

        public SalesReportModel.DashboardSummary              summary;
        public List<SalesReportModel.OrderSalesRow>           orderSales;
        public List<SalesReportModel.ReservationSalesRow>     reservationSales;
        public List<SalesReportModel.CombinedRevenueRow>      combinedRevenue;
        public List<SalesReportModel.ProductPerformanceRow>   productPerformance;
        public List<SalesReportModel.PaymentMethodRow>        paymentMethods;
        public List<SalesReportModel.IngredientCostRow>       ingredientCosts;
        public List<SalesReportModel.PackagingCostRow>        packagingCosts;
        public SalesReportModel.GrossProfit                   grossProfit;
        /** Event reservations status breakdown */
        public List<SalesReportModel.ReservationStatusRow>    reservationStatus;
        /** Food reservations status breakdown (separate from events) */
        public List<SalesReportModel.ReservationStatusRow>    foodReservationStatus;
        public List<SalesReportModel.MonthlyTrendRow>         monthlyTrend;

        @FunctionalInterface
        public interface Callback {
            void onComplete(AllReportData data);
        }
    }

    // ── Shutdown ──────────────────────────────────────────────────────────

    /** Call from Application.stop(). */
    public static void shutdown() {
        EXECUTOR.shutdown();
    }
}