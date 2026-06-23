package com.example.orderingsystem.SalesReport;

import java.io.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * SalesReportExcelExporter — Generates a professional multi-sheet CSV report.
 * Uses pure Java CSV (no external library needed) so it works without Apache POI.
 * The output is a ZIP of multiple CSV files that Excel/Google Sheets can open.
 *
 * If you want real .xlsx, add Apache POI to pom.xml and swap the implementation.
 * For maximum compatibility with your current Maven setup, we use CSV format.
 */
public class SalesReportExcelExporter {

    private static final String COMPANY_NAME = "ZNK Restaurant";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DATETIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * Exports all report data to a single CSV file (multi-section).
     * Returns the File object pointing to the saved file.
     */
    public File exportToCSV(
            SalesReportModel.DashboardSummary summary,
            List<SalesReportModel.OrderSalesRow> orderSales,
            List<SalesReportModel.ReservationSalesRow> resSales,
            List<SalesReportModel.ProductPerformanceRow> products,
            List<SalesReportModel.IngredientCostRow> ingredients,
            List<SalesReportModel.PackagingCostRow> packaging,
            List<SalesReportModel.PaymentMethodRow> payments,
            SalesReportModel.GrossProfit grossProfit,
            List<SalesReportModel.MonthlyTrendRow> monthlyTrend,
            LocalDate startDate, LocalDate endDate,
            File targetFile) throws IOException {

        try (PrintWriter writer = new PrintWriter(new OutputStreamWriter(
                new FileOutputStream(targetFile), "UTF-8"))) {

            // ── Header ──
            writeLine(writer, "COMPANY", COMPANY_NAME);
            writeLine(writer, "REPORT TITLE", "Sales Report");
            writeLine(writer, "PERIOD", startDate.format(DATE_FMT) + " to " + endDate.format(DATE_FMT));
            writeLine(writer, "GENERATED", LocalDateTime.now().format(DATETIME_FMT));
            writer.println();

            // ── Section 1: Dashboard ──
            writeSectionHeader(writer, "DASHBOARD SUMMARY");
            writeLine(writer, "Metric", "Value");
            writeLine(writer, "Total Sales Today",     formatCurrency(summary.getTotalSalesToday()));
            writeLine(writer, "Total Sales This Week", formatCurrency(summary.getTotalSalesWeek()));
            writeLine(writer, "Total Sales This Month",formatCurrency(summary.getTotalSalesMonth()));
            writeLine(writer, "Total Orders",          String.valueOf(summary.getTotalOrders()));
            writeLine(writer, "Total Reservations",    String.valueOf(summary.getTotalReservations()));
            writeLine(writer, "Average Order Value",   formatCurrency(summary.getAverageOrderValue()));
            writeLine(writer, "Pending Orders",        String.valueOf(summary.getPendingOrders()));
            writeLine(writer, "Completed Orders",      String.valueOf(summary.getCompletedOrders()));
            writeLine(writer, "Cancelled Orders",      String.valueOf(summary.getCancelledOrders()));
            writeLine(writer, "Food Revenue",          formatCurrency(summary.getFoodRevenue()));
            writeLine(writer, "Reservation Revenue",   formatCurrency(summary.getReservationRevenue()));
            writeLine(writer, "Total Revenue",         formatCurrency(summary.getTotalRevenue()));
            writer.println();

            // ── Section 2: Order Sales ──
            writeSectionHeader(writer, "ORDER SALES REPORT");
            writeLine(writer, "Date", "Orders Count", "Revenue (PHP)");
            for (SalesReportModel.OrderSalesRow row : orderSales) {
                writeLine(writer, row.getDate(),
                        String.valueOf(row.getOrderCount()),
                        formatNumber(row.getRevenue()));
            }
            // Totals
            double orderTotal = orderSales.stream().mapToDouble(SalesReportModel.OrderSalesRow::getRevenue).sum();
            int    orderCount = orderSales.stream().mapToInt(SalesReportModel.OrderSalesRow::getOrderCount).sum();
            writeLine(writer, "TOTAL", String.valueOf(orderCount), formatNumber(orderTotal));
            writer.println();

            // ── Section 3: Reservation Sales ──
            writeSectionHeader(writer, "RESERVATION SALES REPORT");
            writeLine(writer, "Package", "Bookings", "Revenue (PHP)");
            for (SalesReportModel.ReservationSalesRow row : resSales) {
                writeLine(writer, row.getPackageName(),
                        String.valueOf(row.getBookings()),
                        formatNumber(row.getRevenue()));
            }
            double resTotal = resSales.stream().mapToDouble(SalesReportModel.ReservationSalesRow::getRevenue).sum();
            int    resCount = resSales.stream().mapToInt(SalesReportModel.ReservationSalesRow::getBookings).sum();
            writeLine(writer, "TOTAL", String.valueOf(resCount), formatNumber(resTotal));
            writer.println();

            // ── Section 4: Best Sellers / Product Performance ──
            writeSectionHeader(writer, "PRODUCT PERFORMANCE (TOP SELLERS)");
            writeLine(writer, "Food Name", "Quantity Sold", "Revenue (PHP)");
            for (SalesReportModel.ProductPerformanceRow row : products) {
                writeLine(writer, row.getFoodName(),
                        String.valueOf(row.getQuantitySold()),
                        formatNumber(row.getRevenue()));
            }
            writer.println();

            // ── Section 5: Payment Methods ──
            writeSectionHeader(writer, "PAYMENT METHOD REPORT");
            writeLine(writer, "Payment Method", "Transactions", "Revenue (PHP)");
            for (SalesReportModel.PaymentMethodRow row : payments) {
                writeLine(writer, row.getPaymentMethod(),
                        String.valueOf(row.getCount()),
                        formatNumber(row.getRevenue()));
            }
            writer.println();

            // ── Section 6: Ingredient Costs ──
            writeSectionHeader(writer, "INGREDIENT COST REPORT");
            writeLine(writer, "Ingredient", "Used Quantity", "Unit", "Total Cost (PHP)");
            for (SalesReportModel.IngredientCostRow row : ingredients) {
                writeLine(writer, row.getIngredient(),
                        formatNumber(row.getUsedQuantity()),
                        row.getUnit(),
                        formatNumber(row.getCost()));
            }
            double ingTotal = ingredients.stream().mapToDouble(SalesReportModel.IngredientCostRow::getCost).sum();
            writeLine(writer, "TOTAL INGREDIENT COST", "", "", formatNumber(ingTotal));
            writer.println();

            // ── Section 7: Packaging Costs ──
            writeSectionHeader(writer, "PACKAGING COST REPORT");
            writeLine(writer, "Packaging Item", "Used Quantity", "Unit", "Total Cost (PHP)");
            for (SalesReportModel.PackagingCostRow row : packaging) {
                writeLine(writer, row.getPackagingItem(),
                        formatNumber(row.getUsedQuantity()),
                        row.getUnit(),
                        formatNumber(row.getCost()));
            }
            double pkgTotal = packaging.stream().mapToDouble(SalesReportModel.PackagingCostRow::getCost).sum();
            writeLine(writer, "TOTAL PACKAGING COST", "", "", formatNumber(pkgTotal));
            writer.println();

            // ── Section 8: Gross Profit Analysis ──
            writeSectionHeader(writer, "GROSS PROFIT ANALYSIS");
            writeLine(writer, "Item", "Amount (PHP)");
            writeLine(writer, "Revenue",              formatNumber(grossProfit.getRevenue()));
            writeLine(writer, "(-) Ingredient Cost",  formatNumber(grossProfit.getIngredientCost()));
            writeLine(writer, "(-) Packaging Cost",   formatNumber(grossProfit.getPackagingCost()));
            writeLine(writer, "= GROSS PROFIT",       formatNumber(grossProfit.getGrossProfit()));
            writeLine(writer, "Gross Margin %",       String.format("%.2f%%", grossProfit.getGrossMarginPercent()));
            writer.println();

            // ── Section 9: Monthly Trend ──
            writeSectionHeader(writer, "MONTHLY REVENUE TREND (LAST 12 MONTHS)");
            writeLine(writer, "Month", "Food Revenue (PHP)", "Reservation Revenue (PHP)", "Total Revenue (PHP)");
            for (SalesReportModel.MonthlyTrendRow row : monthlyTrend) {
                writeLine(writer, row.getMonth(),
                        formatNumber(row.getFoodRevenue()),
                        formatNumber(row.getReservationRevenue()),
                        formatNumber(row.getTotalRevenue()));
            }
            writer.println();

            writer.println("--- END OF REPORT ---");
            writer.flush();
        }
        return targetFile;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void writeSectionHeader(PrintWriter w, String title) {
        w.println("=== " + title + " ===");
    }

    private void writeLine(PrintWriter w, String... cols) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < cols.length; i++) {
            sb.append(escapeCSV(cols[i]));
            if (i < cols.length - 1) sb.append(",");
        }
        w.println(sb);
    }

    private String escapeCSV(String val) {
        if (val == null) return "";
        if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
            return "\"" + val.replace("\"", "\"\"") + "\"";
        }
        return val;
    }

    private String formatCurrency(double val) {
        return String.format("PHP %.2f", val);
    }

    private String formatNumber(double val) {
        return String.format("%.2f", val);
    }
}