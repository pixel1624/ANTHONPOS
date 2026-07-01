package com.example.orderingsystem.SalesReport;

import java.io.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Professional accounting-format CSV exporter.
 *
 * FIXES:
 *  - ManagementController was calling pdfExporter.exportToHTML() for CSV — now uses correct exporter
 *  - Parameter order corrected to match exportToCSV() signature
 *  - UTF-8 BOM for Excel compatibility
 *  - All sections fully populated
 */
public class SalesReportExcelExporter {

    private static final String COMPANY = "ZNK Restaurant";
    private static final DateTimeFormatter DFMT  = DateTimeFormatter.ofPattern("MMMM dd, yyyy");
    private static final DateTimeFormatter DTFMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final String SEP = "════════════════════════════════════════════════════════════════════════";
    private static final String DIV = "────────────────────────────────────────────────────────────────────────";

    public File exportToCSV(
            SalesReportModel.DashboardSummary              summary,
            List<SalesReportModel.OrderSalesRow>            orderSales,
            List<SalesReportModel.ReservationSalesRow>      resSales,
            List<SalesReportModel.ProductPerformanceRow>    products,
            List<SalesReportModel.IngredientCostRow>        ingredients,
            List<SalesReportModel.PackagingCostRow>         packaging,
            List<SalesReportModel.PaymentMethodRow>         payments,
            SalesReportModel.GrossProfit                    grossProfit,
            List<SalesReportModel.MonthlyTrendRow>          monthlyTrend,
            List<SalesReportModel.ReservationStatusRow>     resStatus,
            List<SalesReportModel.ReservationStatusRow>     foodResStatus,
            LocalDate startDate, LocalDate endDate,
            File targetFile) throws IOException {

        try (FileOutputStream fos = new FileOutputStream(targetFile)) {
            fos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});

            try (PrintWriter w = new PrintWriter(new OutputStreamWriter(fos, "UTF-8"))) {
                coverHeader(w, startDate, endDate);
                blank(w);
                writeDashboard(w, summary);
                blank(w);
                writeSegmentBreakdown(w, summary);
                blank(w);
                writeRevenueBreakdown(w, summary);
                blank(w);
                writeOrderSales(w, orderSales);
                blank(w);
                writeEventReservationSales(w, resSales);
                blank(w);
                writeProductPerformance(w, products);
                blank(w);
                writePaymentMethods(w, payments);
                blank(w);
                writeIngredientCosts(w, ingredients);
                blank(w);
                writePackagingCosts(w, packaging);
                blank(w);
                writeGrossProfit(w, grossProfit);
                blank(w);
                writeReservationStatus(w, resStatus, foodResStatus);
                blank(w);
                writeMonthlyTrend(w, monthlyTrend);
                blank(w);
                row(w, SEP);
                row(w, "END OF REPORT", COMPANY, "Generated: " + LocalDateTime.now().format(DTFMT));
                row(w, SEP);
                w.flush();
            }
        }
        return targetFile;
    }

    private void coverHeader(PrintWriter w, LocalDate start, LocalDate end) {
        row(w, COMPANY);
        row(w, "SALES AND FINANCIAL REPORT");
        blank(w);
        row(w, "Report Period :", start.format(DFMT) + " to " + end.format(DFMT));
        row(w, "Generated On  :", LocalDateTime.now().format(DTFMT));
        row(w, "Currency      :", "Philippine Peso (PHP)");
        row(w, "Prepared by   :", COMPANY + " — Internal Accounting");
    }

    private void writeDashboard(PrintWriter w, SalesReportModel.DashboardSummary s) {
        sectionHead(w, "SECTION 1  —  EXECUTIVE DASHBOARD SUMMARY");
        row(w, "SALES SNAPSHOT", "Today", "This Week (Mon–Sat)", "This Month", "Period Total", "", "", "");
        divider(w);
        row(w, "Total Revenue",
                cur(s.getTotalSalesToday()), cur(s.getTotalSalesWeek()),
                cur(s.getTotalSalesMonth()), cur(s.getTotalRevenue()), "", "", "");
        row(w, "Food Revenue (Orders + Food Res)",
                "", "", "", cur(s.getFoodRevenue()), "", "", "Orders + Food Reservations");
        row(w, "Event Reservation Revenue",
                "", "", "", cur(s.getReservationRevenue()), "", "", "Venue / event packages");
        blank(w);
        row(w, "KEY PERFORMANCE INDICATORS", "", "", "", "Period Value", "Notes", "", "");
        divider(w);
        row(w, "Average Transaction Value",
                "", "", "", cur(s.getAverageOrderValue()), "Completed food txns", "", "");
        row(w, "Food Transactions Completed",
                "", "", "", num(s.getTotalOrders()), "Orders + Food Reservations", "", "");
        row(w, "Event Reservations Completed",
                "", "", "", num(s.getTotalReservations()), "Event bookings", "", "");
        blank(w);
        int grandAll = s.getAllTimePendingTotal() + s.getAllTimeCompletedTotal() + s.getAllTimeCancelledTotal();
        row(w, "ALL-TIME STATUS  (All Transaction Types)",
                "Pending", "Completed", "Cancelled", "Grand Total", "", "", "");
        divider(w);
        row(w, "All Orders + All Reservations",
                num(s.getAllTimePendingTotal()), num(s.getAllTimeCompletedTotal()),
                num(s.getAllTimeCancelledTotal()), num(grandAll), "", "", "Lifetime record");
    }

    private void writeSegmentBreakdown(PrintWriter w, SalesReportModel.DashboardSummary s) {
        sectionHead(w, "SECTION 2  —  SEGMENT BREAKDOWN  (Period)");
        row(w, "Segment", "Pending", "Completed", "Cancelled",
                "Total Txns", "Revenue (PHP)", "Avg / Txn (PHP)", "Notes");
        divider(w);

        int rC = s.getRawOrderCompleted(), rP = s.getRawOrderPending(), rX = s.getRawOrderCancelled();
        double rRev = s.getOrderRevenue();
        row(w, "Regular Orders",
                num(rP), num(rC), num(rX), num(rP + rC + rX),
                cur(rRev), cur(rC > 0 ? rRev / rC : 0), "Dine-in / Delivery");

        int fC = s.getCompletedFoodReservations(), fP = s.getPendingFoodReservations(), fX = s.getCancelledFoodReservations();
        double fRev = s.getFoodReservationRevenue();
        row(w, "Food Reservations",
                num(fP), num(fC), num(fX), num(fP + fC + fX),
                cur(fRev), cur(fC > 0 ? fRev / fC : 0), "Food-type reservations");

        int eC = s.getCompletedReservations(), eP = s.getPendingReservations(), eX = s.getCancelledReservations();
        double eRev = s.getReservationRevenue();
        row(w, "Event Reservations",
                num(eP), num(eC), num(eX), num(eP + eC + eX),
                cur(eRev), cur(eC > 0 ? eRev / eC : 0), "Venue / event packages");

        divider(w);
        int totP = rP + fP + eP, totC = rC + fC + eC, totX = rX + fX + eX;
        double totRev = rRev + fRev + eRev;
        totalRow(w, "PERIOD TOTAL",
                num(totP), num(totC), num(totX), num(totP + totC + totX),
                cur(totRev), cur(totC > 0 ? totRev / totC : 0), "");
    }

    private void writeRevenueBreakdown(PrintWriter w, SalesReportModel.DashboardSummary s) {
        sectionHead(w, "SECTION 3  —  REVENUE BREAKDOWN  (Period)");
        row(w, "Revenue Source", "", "Transactions", "", "Amount (PHP)", "% of Total", "", "Notes");
        divider(w);

        double total = s.getTotalRevenue();
        double foodSubTotal = s.getFoodRevenue();

        row(w, "Regular Orders",
                "", num(s.getRawOrderCompleted()), "", cur(s.getOrderRevenue()),
                pct(s.getOrderRevenue(), total), "", "");
        row(w, "Food Reservations",
                "", num(s.getCompletedFoodReservations()), "", cur(s.getFoodReservationRevenue()),
                pct(s.getFoodReservationRevenue(), total), "", "");
        divider(w);
        row(w, "Food Revenue Sub-Total",
                "", "", "", cur(foodSubTotal),
                pct(foodSubTotal, total), "", "Subject to ingredient + packaging costs");
        divider(w);
        row(w, "Event Reservations",
                "", num(s.getCompletedReservations()), "", cur(s.getReservationRevenue()),
                pct(s.getReservationRevenue(), total), "", "No direct food/packaging costs");
        divider(w);
        totalRow(w, "GRAND TOTAL REVENUE",
                "", "", "", cur(total), "100.00%", "", "");
    }

    private void writeOrderSales(PrintWriter w, List<SalesReportModel.OrderSalesRow> rows) {
        sectionHead(w, "SECTION 4  —  ORDER SALES DETAIL  (by Date)");
        row(w, "Date", "Regular Orders", "Food Reservations", "Total Transactions",
                "Total Revenue (PHP)", "Avg / Transaction (PHP)", "", "");
        divider(w);

        double totRev = 0; int totCount = 0, totReg = 0, totFood = 0;
        for (SalesReportModel.OrderSalesRow r : rows) {
            int cnt = r.getOrderCount();
            double rev = r.getRevenue();
            row(w, r.getDate(),
                    num(r.getRegularOrderCount()), num(r.getFoodResCount()),
                    num(cnt), cur(rev), cur(cnt > 0 ? rev / cnt : 0), "", "");
            totRev += rev; totCount += cnt;
            totReg += r.getRegularOrderCount(); totFood += r.getFoodResCount();
        }
        if (rows.isEmpty()) row(w, "(No order data for selected period)");

        divider(w);
        totalRow(w, "TOTALS",
                num(totReg), num(totFood), num(totCount),
                cur(totRev), cur(totCount > 0 ? totRev / totCount : 0), "", "");
    }

    private void writeEventReservationSales(PrintWriter w, List<SalesReportModel.ReservationSalesRow> rows) {
        sectionHead(w, "SECTION 5  —  EVENT RESERVATION SALES  (by Package)");
        row(w, "#", "Package Name", "", "Bookings", "Revenue (PHP)", "Avg / Booking (PHP)", "% of Total", "");
        divider(w);

        double total = rows.stream().mapToDouble(SalesReportModel.ReservationSalesRow::getRevenue).sum();
        int totBookings = 0, rank = 1;

        for (SalesReportModel.ReservationSalesRow r : rows) {
            row(w, num(rank++), r.getPackageName(), "",
                    num(r.getBookings()), cur(r.getRevenue()),
                    cur(r.getBookings() > 0 ? r.getRevenue() / r.getBookings() : 0),
                    pct(r.getRevenue(), total), "");
            totBookings += r.getBookings();
        }
        if (rows.isEmpty()) row(w, "", "(No event reservation data for period)");

        divider(w);
        totalRow(w, "", "TOTAL", "", num(totBookings),
                cur(total), cur(totBookings > 0 ? total / totBookings : 0), "100.00%", "");
    }

    private void writeProductPerformance(PrintWriter w, List<SalesReportModel.ProductPerformanceRow> rows) {
        sectionHead(w, "SECTION 6  —  PRODUCT PERFORMANCE  (Top Sellers)");
        row(w, "Rank", "Product Name", "", "Qty Sold", "", "Revenue (PHP)", "% of Product Revenue", "");
        divider(w);

        double total = rows.stream().mapToDouble(SalesReportModel.ProductPerformanceRow::getRevenue).sum();
        int totQty = 0, rank = 1;

        for (SalesReportModel.ProductPerformanceRow r : rows) {
            String medal = rank == 1 ? "[1st]" : rank == 2 ? "[2nd]" : rank == 3 ? "[3rd]" : "";
            row(w, num(rank++), r.getFoodName(), medal,
                    num(r.getQuantitySold()), "", cur(r.getRevenue()),
                    pct(r.getRevenue(), total), "");
            totQty += r.getQuantitySold();
        }
        if (rows.isEmpty()) row(w, "", "(No product data for period)");

        divider(w);
        totalRow(w, "", "TOTAL", "", num(totQty), "", cur(total), "100.00%", "");
    }

    private void writePaymentMethods(PrintWriter w, List<SalesReportModel.PaymentMethodRow> rows) {
        sectionHead(w, "SECTION 7  —  PAYMENT METHOD ANALYSIS");
        row(w, "Payment Method", "", "", "Transactions", "Revenue (PHP)", "Avg / Txn (PHP)", "% of Total", "");
        divider(w);

        double total = rows.stream().mapToDouble(SalesReportModel.PaymentMethodRow::getRevenue).sum();
        int totTxn = 0;

        for (SalesReportModel.PaymentMethodRow r : rows) {
            row(w, r.getPaymentMethod(), "", "",
                    num(r.getCount()), cur(r.getRevenue()),
                    cur(r.getCount() > 0 ? r.getRevenue() / r.getCount() : 0),
                    pct(r.getRevenue(), total), "");
            totTxn += r.getCount();
        }
        if (rows.isEmpty()) row(w, "(No payment data for period)");

        divider(w);
        totalRow(w, "TOTAL", "", "", num(totTxn),
                cur(total), cur(totTxn > 0 ? total / totTxn : 0), "100.00%", "");
    }

    private void writeIngredientCosts(PrintWriter w, List<SalesReportModel.IngredientCostRow> rows) {
        sectionHead(w, "SECTION 8  —  INGREDIENT COST REPORT");
        row(w, "Ingredient Name", "Used Quantity", "Unit", "", "Est. Unit Cost (PHP)", "Total Cost (PHP)", "% of Ingredient Cost", "");
        divider(w);

        double total = rows.stream().mapToDouble(SalesReportModel.IngredientCostRow::getCost).sum();
        for (SalesReportModel.IngredientCostRow r : rows) {
            row(w, r.getIngredient(), dec(r.getUsedQuantity()), r.getUnit(), "",
                    cur(r.getUsedQuantity() > 0 ? r.getCost() / r.getUsedQuantity() : 0),
                    cur(r.getCost()), pct(r.getCost(), total), "");
        }
        if (rows.isEmpty()) row(w, "(No ingredient data — verify menu_ingredients table)");

        divider(w);
        totalRow(w, "TOTAL INGREDIENT COST", "", "", "", "", cur(total), "100.00%", "");
    }

    private void writePackagingCosts(PrintWriter w, List<SalesReportModel.PackagingCostRow> rows) {
        sectionHead(w, "SECTION 9  —  PACKAGING COST REPORT");
        row(w, "Packaging Item", "Used Quantity", "Unit", "", "Est. Unit Cost (PHP)", "Total Cost (PHP)", "% of Packaging Cost", "");
        divider(w);

        double total = rows.stream().mapToDouble(SalesReportModel.PackagingCostRow::getCost).sum();
        for (SalesReportModel.PackagingCostRow r : rows) {
            row(w, r.getPackagingItem(), dec(r.getUsedQuantity()), r.getUnit(), "",
                    cur(r.getUsedQuantity() > 0 ? r.getCost() / r.getUsedQuantity() : 0),
                    cur(r.getCost()), pct(r.getCost(), total), "");
        }
        if (rows.isEmpty()) row(w, "(No packaging data — verify order_packaging / reservation_packaging tables)");

        divider(w);
        totalRow(w, "TOTAL PACKAGING COST", "", "", "", "", cur(total), "100.00%", "");
    }

    private void writeGrossProfit(PrintWriter w, SalesReportModel.GrossProfit gp) {
        sectionHead(w, "SECTION 10  —  GROSS PROFIT ANALYSIS");
        row(w, "Item", "", "", "", "Amount (PHP)", "% of Food Revenue", "Notes", "");
        divider(w);

        double totDed = gp.getIngredientCost() + gp.getPackagingCost();
        row(w, "Food Revenue  (Orders + Food Reservations)",
                "", "", "", cur(gp.getFoodRevenue()), "100.00%", "Revenue base for cost calculation", "");
        row(w, "  (-) Ingredient Cost",
                "", "", "", cur(gp.getIngredientCost()),
                pct(gp.getIngredientCost(), gp.getFoodRevenue()), "From menu_ingredients", "");
        row(w, "  (-) Packaging Cost",
                "", "", "", cur(gp.getPackagingCost()),
                pct(gp.getPackagingCost(), gp.getFoodRevenue()), "From order_packaging", "");
        divider(w);
        row(w, "  Total Deductions",
                "", "", "", cur(totDed), pct(totDed, gp.getFoodRevenue()), "", "");
        divider(w);
        totalRow(w, "= FOOD GROSS PROFIT",
                "", "", "", cur(gp.getGrossProfit()),
                String.format("%.2f%% (Gross Margin)", gp.getGrossMarginPercent()),
                gp.getGrossProfit() >= 0 ? "PROFITABLE" : "LOSS", "");

        blank(w);
        row(w, "ADDITIONAL INCOME  (No Direct Food Costs)", "", "", "", "", "", "", "");
        divider(w);
        row(w, "Event Reservation Revenue",
                "", "", "", cur(gp.getEventReservationRevenue()), "",
                "Venue / event packages — no ingredient or packaging costs deducted", "");
        divider(w);
        totalRow(w, "TOTAL INCOME  (Food Gross Profit + Event Revenue)",
                "", "", "", cur(gp.getTotalIncomeWithEvents()), "", "Combined business income", "");
    }

    private void writeReservationStatus(PrintWriter w,
                                        List<SalesReportModel.ReservationStatusRow> resStatus,
                                        List<SalesReportModel.ReservationStatusRow> foodResStatus) {

        sectionHead(w, "SECTION 11  —  RESERVATION STATUS REPORT  (Period)");

        row(w, "A.  EVENT RESERVATIONS — Status Breakdown", "", "", "", "", "", "", "");
        row(w, "Status", "", "", "", "Count", "% of Event Res.", "", "");
        divider(w);

        int totEvent = resStatus == null ? 0
                : resStatus.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        if (resStatus != null && !resStatus.isEmpty()) {
            for (SalesReportModel.ReservationStatusRow r : resStatus)
                row(w, r.getStatus(), "", "", "", num(r.getCount()), pct(r.getCount(), totEvent), "", "");
        } else {
            row(w, "(No event reservations in period)");
        }
        divider(w);
        totalRow(w, "TOTAL EVENT RESERVATIONS", "", "", "", num(totEvent), "100.00%", "", "");

        blank(w);

        row(w, "B.  FOOD RESERVATIONS — Status Breakdown", "", "", "", "", "", "", "");
        row(w, "Status", "", "", "", "Count", "% of Food Res.", "", "");
        divider(w);

        int totFood = foodResStatus == null ? 0
                : foodResStatus.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        if (foodResStatus != null && !foodResStatus.isEmpty()) {
            for (SalesReportModel.ReservationStatusRow r : foodResStatus)
                row(w, r.getStatus(), "", "", "", num(r.getCount()), pct(r.getCount(), totFood), "", "");
        } else {
            row(w, "(No food reservations in period)");
        }
        divider(w);
        totalRow(w, "TOTAL FOOD RESERVATIONS", "", "", "", num(totFood), "100.00%", "", "");
    }

    private void writeMonthlyTrend(PrintWriter w, List<SalesReportModel.MonthlyTrendRow> rows) {
        sectionHead(w, "SECTION 12  —  MONTHLY REVENUE TREND  (Last 12 Months)");
        row(w, "Month", "Regular Orders (PHP)", "Food Reservations (PHP)",
                "Food Revenue Total (PHP)", "Event Reservations (PHP)",
                "Total Revenue (PHP)", "Month-on-Month Change", "");
        divider(w);

        double prev = 0;
        for (SalesReportModel.MonthlyTrendRow r : rows) {
            String mom = prev > 0
                    ? String.format("%+.2f%%", ((r.getTotalRevenue() - prev) / prev) * 100.0)
                    : "—";
            row(w, r.getMonth(),
                    cur(r.getOrderRevenue()),
                    cur(r.getFoodReservationRevenue()),
                    cur(r.getFoodRevenue()),
                    cur(r.getEventReservationRevenue()),
                    cur(r.getTotalRevenue()),
                    mom, "");
            prev = r.getTotalRevenue();
        }
        if (rows.isEmpty()) row(w, "(No trend data available)");

        divider(w);
        double s1 = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getOrderRevenue).sum();
        double s2 = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getFoodReservationRevenue).sum();
        double s3 = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getFoodRevenue).sum();
        double s4 = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getEventReservationRevenue).sum();
        double s5 = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getTotalRevenue).sum();
        totalRow(w, "12-MONTH TOTAL", cur(s1), cur(s2), cur(s3), cur(s4), cur(s5), "", "");
    }

    // ─── LAYOUT HELPERS ──────────────────────────────────────────────────────

    private void sectionHead(PrintWriter w, String title) {
        row(w, SEP);
        row(w, title);
        row(w, SEP);
    }

    private void divider(PrintWriter w) { row(w, DIV); }

    private void blank(PrintWriter w) { w.println(",,,,,,,"); }

    private void totalRow(PrintWriter w, String... cols) {
        if (cols.length > 0) cols[0] = ">>> " + cols[0];
        row(w, cols);
    }

    private void row(PrintWriter w, String... cols) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i > 0) sb.append(',');
            sb.append(i < cols.length ? escape(cols[i]) : "");
        }
        w.println(sb);
    }

    // ─── VALUE FORMATTERS ────────────────────────────────────────────────────

    private String escape(String v) {
        if (v == null || v.isEmpty()) return "";
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r"))
            return "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }

    private String cur(double v)  { return String.format("PHP %,.2f", v); }
    private String num(int v)     { return String.valueOf(v); }
    private String dec(double v)  { return String.format("%.2f", v); }

    private String pct(double part, double total) {
        return total > 0 ? String.format("%.2f%%", (part / total) * 100.0) : "0.00%";
    }
    private String pct(int part, int total) {
        return total > 0 ? String.format("%.2f%%", (part * 100.0) / total) : "0.00%";
    }
}