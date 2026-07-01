package com.example.orderingsystem.SalesReport;

import java.io.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Generates a professional, fully-printable HTML report for the Sales Report.
 *
 * HOW TO USE:
 *   Open the saved .html file in Chrome/Edge → Ctrl+P → "Save as PDF"
 *
 * WHAT'S INCLUDED (updated):
 *   1.  Cover page
 *   2.  Table of Contents
 *   3.  Executive Dashboard  (KPI cards with Today / Week / Month / Period)
 *   4.  Segment Breakdown    (Regular Orders, Food Res, Event Res — each with full detail)
 *   5.  Revenue Analysis     (sources, sub-totals, grand total)
 *   6.  Order Sales Detail   (by date, regular + food res separated)
 *   7.  Event Reservation Sales (by package)
 *   8.  Product Performance  (top sellers + visual bar chart)
 *   9.  Payment Methods      (with visual percentage bars)
 *  10.  Ingredient Cost      (table + total)
 *  11.  Packaging Cost       (table + total)
 *  12.  Gross Profit         (updated: Food GP + Event Revenue + Total Income)
 *  13.  Reservation Status   (Event + Food — separate tables)
 *  14.  Monthly Trend        (all 3 revenue streams: Orders / Food Res / Event Res)
 */
public class SalesReportPDFExporter {

    private static final String COMPANY = "ZNK Restaurant";
    private static final DateTimeFormatter DFMT  = DateTimeFormatter.ofPattern("MMMM dd, yyyy");
    private static final DateTimeFormatter DTFMT = DateTimeFormatter.ofPattern("MMMM dd, yyyy  HH:mm:ss");

    // ─── PUBLIC API ──────────────────────────────────────────────────────────

    /**
     * Updated signature: adds foodResStatus (food reservation status — was missing before).
     */
    public File exportToHTML(
            SalesReportModel.DashboardSummary              summary,
            List<SalesReportModel.OrderSalesRow>            orderSales,
            List<SalesReportModel.ReservationSalesRow>      resSales,
            List<SalesReportModel.ProductPerformanceRow>    products,
            List<SalesReportModel.IngredientCostRow>        ingredients,
            List<SalesReportModel.PackagingCostRow>         packaging,
            List<SalesReportModel.PaymentMethodRow>         payments,
            SalesReportModel.GrossProfit                    grossProfit,
            List<SalesReportModel.ReservationStatusRow>     resStatus,
            List<SalesReportModel.ReservationStatusRow>     foodResStatus,
            List<SalesReportModel.MonthlyTrendRow>          monthlyTrend,
            LocalDate startDate, LocalDate endDate,
            File targetFile) throws IOException {

        StringBuilder html = new StringBuilder(65536);
        html.append(htmlHead(startDate, endDate));
        html.append(buildCover(startDate, endDate));
        html.append(buildTOC());
        html.append(buildDashboard(summary));
        html.append(buildSegments(summary));
        html.append(buildRevenueAnalysis(summary));
        html.append(buildOrderSales(orderSales));
        html.append(buildEventResSales(resSales));
        html.append(buildProducts(products));
        html.append(buildPayments(payments));
        html.append(buildIngredients(ingredients));
        html.append(buildPackaging(packaging));
        html.append(buildGrossProfit(grossProfit));
        html.append(buildResStatus(resStatus, foodResStatus));
        html.append(buildMonthlyTrend(monthlyTrend));
        html.append(buildFooter());

        try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(targetFile), "UTF-8")) {
            w.write(html.toString());
        }
        return targetFile;
    }

    // ─── HTML SKELETON ───────────────────────────────────────────────────────

    private String htmlHead(LocalDate start, LocalDate end) {
        return "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n" +
                "<meta charset=\"UTF-8\">\n" +
                "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "<title>" + esc(COMPANY) + " — Sales Report</title>\n" +
                "<style>\n" + css() + "\n</style>\n</head>\n<body>\n<div class=\"page\">\n";
    }

    private String css() {
        return
                "* { margin:0; padding:0; box-sizing:border-box; }\n" +
                        "body { font-family:'Segoe UI',system-ui,Arial,sans-serif; background:#f1f5f9; color:#1e293b; font-size:13px; line-height:1.6; }\n" +
                        ".page { max-width:1100px; margin:0 auto; padding:24px; }\n" +
                        "@media print {\n" +
                        "  body { background:#fff; }\n" +
                        "  .no-print { display:none !important; }\n" +
                        "  .section { box-shadow:none !important; border:1px solid #e2e8f0; }\n" +
                        "  .page-break { page-break-before:always; }\n" +
                        "  .cover { -webkit-print-color-adjust:exact; print-color-adjust:exact; }\n" +
                        "  .profit-block { -webkit-print-color-adjust:exact; print-color-adjust:exact; }\n" +
                        "}\n" +

                        /* Cover */
                        ".cover { background:linear-gradient(135deg,#0f172a 0%,#1e293b 55%,#1e3a5f 100%);\n" +
                        "  color:#fff; border-radius:16px; padding:52px 40px; margin-bottom:26px; text-align:center; }\n" +
                        ".cover-company { font-size:38px; font-weight:900; letter-spacing:3px; color:#60a5fa; }\n" +
                        ".cover-tagline { font-size:13px; color:#94a3b8; margin-top:4px; letter-spacing:1px; }\n" +
                        ".cover-title { font-size:20px; margin-top:14px; color:#e2e8f0; font-weight:300; }\n" +
                        ".cover-period { display:inline-block; background:rgba(96,165,250,.15); border:1px solid rgba(96,165,250,.4);\n" +
                        "  border-radius:8px; padding:10px 28px; margin-top:20px; font-size:15px; color:#bfdbfe; }\n" +
                        ".cover-meta { margin-top:16px; font-size:11px; color:#64748b; }\n" +

                        /* TOC */
                        ".toc { background:#fff; border-radius:12px; padding:20px 28px; margin-bottom:22px;\n" +
                        "  border-left:4px solid #2563eb; box-shadow:0 1px 4px rgba(0,0,0,.07); }\n" +
                        ".toc-title { font-weight:700; font-size:14px; margin-bottom:12px; color:#1e293b; }\n" +
                        ".toc-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(230px,1fr)); gap:6px; }\n" +
                        ".toc-item { font-size:12px; color:#2563eb; text-decoration:none; padding:4px 8px; border-radius:4px; }\n" +
                        ".toc-item:hover { background:#eff6ff; }\n" +

                        /* Section */
                        ".section { background:#fff; border-radius:12px; padding:24px 28px; margin-bottom:22px;\n" +
                        "  box-shadow:0 1px 4px rgba(0,0,0,.07); }\n" +
                        ".sec-hdr { display:flex; align-items:center; gap:10px; margin-bottom:18px;\n" +
                        "  padding-bottom:12px; border-bottom:2px solid #f1f5f9; }\n" +
                        ".sec-icon { font-size:20px; }\n" +
                        ".sec-title { font-size:16px; font-weight:700; color:#1e293b; }\n" +
                        ".sec-badge { margin-left:auto; font-size:11px; background:#eff6ff; color:#2563eb;\n" +
                        "  border-radius:12px; padding:2px 10px; font-weight:600; white-space:nowrap; }\n" +

                        /* KPI grid */
                        ".kpi-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(170px,1fr)); gap:12px; margin-bottom:18px; }\n" +
                        ".kpi-card { border-radius:10px; padding:16px 14px; text-align:center; border:1px solid; }\n" +
                        ".kpi-lbl { font-size:10px; font-weight:700; text-transform:uppercase; letter-spacing:.7px; color:#64748b; margin-bottom:6px; }\n" +
                        ".kpi-val { font-size:22px; font-weight:800; }\n" +
                        ".kpi-sub { font-size:11px; color:#94a3b8; margin-top:4px; }\n" +
                        ".c-blue  { background:#eff6ff; border-color:#bfdbfe; } .c-blue  .kpi-val { color:#2563eb; }\n" +
                        ".c-green { background:#f0fdf4; border-color:#bbf7d0; } .c-green .kpi-val { color:#16a34a; }\n" +
                        ".c-amber { background:#fffbeb; border-color:#fde68a; } .c-amber .kpi-val { color:#d97706; }\n" +
                        ".c-red   { background:#fef2f2; border-color:#fecaca; } .c-red   .kpi-val { color:#dc2626; }\n" +
                        ".c-purple{ background:#faf5ff; border-color:#e9d5ff; } .c-purple .kpi-val{ color:#7c3aed; }\n" +

                        /* Segment cards */
                        ".seg-grid { display:grid; grid-template-columns:repeat(auto-fill,minmax(290px,1fr)); gap:16px; margin-bottom:4px; }\n" +
                        ".seg { border-radius:10px; padding:18px; border:1px solid; }\n" +
                        ".seg.s-orders  { background:#f0f9ff; border-color:#bae6fd; }\n" +
                        ".seg.s-foodres { background:#f0fdf4; border-color:#bbf7d0; }\n" +
                        ".seg.s-eventres{ background:#faf5ff; border-color:#e9d5ff; }\n" +
                        ".seg-title { font-weight:700; font-size:13px; margin-bottom:10px; display:flex; justify-content:space-between; align-items:center; }\n" +
                        ".seg-row   { display:flex; justify-content:space-between; font-size:12px; margin-bottom:4px; color:#475569; }\n" +
                        ".seg-row .sv { font-weight:600; color:#1e293b; }\n" +
                        ".seg-rev { font-size:21px; font-weight:800; color:#16a34a; margin-top:10px; }\n" +
                        ".seg-avg { font-size:11px; color:#64748b; margin-top:2px; }\n" +

                        /* Tables */
                        "table { width:100%; border-collapse:collapse; font-size:12.5px; }\n" +
                        "thead tr { background:#1e293b; color:#f1f5f9; }\n" +
                        "thead th { padding:10px 12px; text-align:left; font-size:11px; font-weight:700; text-transform:uppercase; letter-spacing:.5px; white-space:nowrap; }\n" +
                        "tbody tr:nth-child(even) { background:#f8fafc; }\n" +
                        "tbody tr:hover { background:#eff6ff; }\n" +
                        "tbody td { padding:9px 12px; border-bottom:1px solid #f1f5f9; vertical-align:middle; }\n" +
                        "tfoot tr { background:#1e293b; color:#f1f5f9; font-weight:700; }\n" +
                        "tfoot td { padding:10px 12px; }\n" +
                        ".tr { text-align:right; } .tc { text-align:center; }\n" +
                        ".currency { text-align:right; color:#16a34a; font-weight:700; font-variant-numeric:tabular-nums; }\n" +
                        ".hl { color:#2563eb; font-weight:600; }\n" +
                        ".num { text-align:right; font-variant-numeric:tabular-nums; }\n" +

                        /* Badges */
                        ".badge { display:inline-block; padding:2px 9px; border-radius:10px; font-size:11px; font-weight:600; }\n" +
                        ".bg-green  { background:#dcfce7; color:#166534; }\n" +
                        ".bg-amber  { background:#fef3c7; color:#92400e; }\n" +
                        ".bg-red    { background:#fee2e2; color:#991b1b; }\n" +
                        ".bg-blue   { background:#dbeafe; color:#1e40af; }\n" +

                        /* Bar chart */
                        ".bar-row { display:flex; align-items:center; gap:10px; margin-bottom:8px; }\n" +
                        ".bar-lbl { width:160px; font-size:11.5px; color:#374151; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }\n" +
                        ".bar-track { flex:1; background:#f1f5f9; border-radius:4px; height:18px; overflow:hidden; }\n" +
                        ".bar-fill { height:100%; border-radius:4px; }\n" +
                        ".bf-blue  { background:linear-gradient(90deg,#2563eb,#60a5fa); }\n" +
                        ".bf-green { background:linear-gradient(90deg,#16a34a,#4ade80); }\n" +
                        ".bf-amber { background:linear-gradient(90deg,#d97706,#fbbf24); }\n" +
                        ".bf-purple{ background:linear-gradient(90deg,#7c3aed,#a78bfa); }\n" +
                        ".bar-val  { min-width:100px; text-align:right; font-size:11.5px; font-weight:700; color:#2563eb; }\n" +

                        /* Stacked trend bar */
                        ".trend-row { display:flex; align-items:center; gap:8px; margin-bottom:6px; }\n" +
                        ".trend-lbl { width:70px; font-size:11px; color:#64748b; }\n" +
                        ".trend-track { flex:1; display:flex; height:16px; border-radius:4px; overflow:hidden; gap:1px; }\n" +
                        ".tf-orders { background:#2563eb; }\n" +
                        ".tf-foodres { background:#16a34a; }\n" +
                        ".tf-event  { background:#7c3aed; }\n" +
                        ".trend-total { min-width:100px; text-align:right; font-size:11px; font-weight:600; color:#374151; }\n" +
                        ".trend-legend { display:flex; gap:16px; font-size:11px; color:#64748b; margin-bottom:10px; }\n" +
                        ".tleg { display:flex; align-items:center; gap:4px; }\n" +
                        ".tleg-dot { width:10px; height:10px; border-radius:2px; }\n" +

                        /* Revenue source cards */
                        ".rev3 { display:grid; grid-template-columns:repeat(3,1fr); gap:12px; margin-bottom:16px; }\n" +
                        ".rev-card { border-radius:8px; padding:14px; text-align:center; }\n" +
                        ".rev-card.rc-order  { background:#eff6ff; }\n" +
                        ".rev-card.rc-food   { background:#f0fdf4; }\n" +
                        ".rev-card.rc-event  { background:#faf5ff; }\n" +
                        ".rev-lbl  { font-size:10px; font-weight:700; text-transform:uppercase; letter-spacing:.6px; color:#64748b; margin-bottom:5px; }\n" +
                        ".rev-amt  { font-size:18px; font-weight:800; }\n" +
                        ".rc-order .rev-amt { color:#2563eb; } .rc-food .rev-amt { color:#16a34a; } .rc-event .rev-amt { color:#7c3aed; }\n" +
                        ".rev-pct  { font-size:11px; color:#94a3b8; margin-top:3px; }\n" +

                        /* Profit block */
                        ".profit-block { background:#0f172a; color:#f1f5f9; border-radius:12px; padding:24px; }\n" +
                        ".pline { display:flex; justify-content:space-between; padding:8px 0; border-bottom:1px solid #334155; font-size:14px; }\n" +
                        ".pline:last-child { border-bottom:none; }\n" +
                        ".pline.ded .pval { color:#f87171; }\n" +
                        ".pline.total { font-size:18px; font-weight:900; border-top:2px solid #475569; border-bottom:none; margin-top:8px; padding-top:14px; }\n" +
                        ".pline.total .pval { color:#4ade80; }\n" +
                        ".pline.event .pval { color:#60a5fa; }\n" +
                        ".pline.income .pval { color:#a78bfa; }\n" +
                        ".margin-pill { background:#4ade80; color:#0f172a; font-weight:900; padding:4px 14px; border-radius:20px; font-size:14px; display:inline-block; margin-top:12px; }\n" +
                        ".margin-pill.loss { background:#f87171; color:#fff; }\n" +

                        /* Status bar */
                        ".sbar-wrap { margin:10px 0 6px; }\n" +
                        ".sbar { display:flex; height:12px; border-radius:6px; overflow:hidden; gap:1px; }\n" +
                        ".sb-p { background:#fbbf24; } .sb-c { background:#16a34a; } .sb-x { background:#dc2626; }\n" +
                        ".sbar-legend { display:flex; gap:14px; font-size:11px; color:#64748b; margin-top:6px; }\n" +
                        ".sl-p::before { content:'●'; color:#fbbf24; margin-right:3px; }\n" +
                        ".sl-c::before { content:'●'; color:#16a34a; margin-right:3px; }\n" +
                        ".sl-x::before { content:'●'; color:#dc2626; margin-right:3px; }\n" +

                        /* Misc */
                        ".two-col { display:grid; grid-template-columns:1fr 1fr; gap:16px; }\n" +
                        ".note { font-size:11px; color:#94a3b8; font-style:italic; margin-top:6px; }\n" +
                        ".empty-row { text-align:center; color:#94a3b8; font-style:italic; padding:20px; }\n" +

                        /* Footer */
                        ".footer { text-align:center; padding:24px; color:#94a3b8; font-size:11px; border-top:1px solid #e2e8f0; margin-top:8px; }\n" +
                        ".print-btn { background:#2563eb; color:#fff; border:none; padding:10px 28px; border-radius:8px;\n" +
                        "  cursor:pointer; font-size:14px; font-weight:700; margin-top:12px; }\n" +
                        ".print-btn:hover { background:#1d4ed8; }";
    }

    // ─── SECTION BUILDERS ────────────────────────────────────────────────────

    private String buildCover(LocalDate start, LocalDate end) {
        return "<div class=\"cover\">\n" +
                "  <div class=\"cover-company\">" + esc(COMPANY) + "</div>\n" +
                "  <div class=\"cover-tagline\">SALES &amp; FINANCIAL MANAGEMENT</div>\n" +
                "  <div class=\"cover-title\">&#x1F4CA; Business Intelligence Report</div>\n" +
                "  <div class=\"cover-period\">" + esc(start.format(DFMT)) + " &nbsp;&#x2192;&nbsp; " + esc(end.format(DFMT)) + "</div>\n" +
                "  <div class=\"cover-meta\">Generated: " + LocalDateTime.now().format(DTFMT) + " &nbsp;|&nbsp; Confidential — Internal Use Only</div>\n" +
                "</div>\n";
    }

    private String buildTOC() {
        String[][] items = {
                {"#s1","1. Executive Dashboard"},{"#s2","2. Segment Breakdown"},
                {"#s3","3. Revenue Analysis"},{"#s4","4. Order Sales Detail"},
                {"#s5","5. Event Reservation Sales"},{"#s6","6. Product Performance"},
                {"#s7","7. Payment Methods"},{"#s8","8. Ingredient Costs"},
                {"#s9","9. Packaging Costs"},{"#s10","10. Gross Profit"},
                {"#s11","11. Reservation Status"},{"#s12","12. Monthly Trend"}
        };
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"toc no-print\">\n<div class=\"toc-title\">&#x1F4CB; Table of Contents</div>\n<div class=\"toc-grid\">\n");
        for (String[] item : items)
            sb.append("  <a class=\"toc-item\" href=\"").append(item[0]).append("\">").append(esc(item[1])).append("</a>\n");
        sb.append("</div>\n</div>\n");
        return sb.toString();
    }

    // ── Section 1: Dashboard ─────────────────────────────────────────────────
    private String buildDashboard(SalesReportModel.DashboardSummary s) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s1\">\n");
        sb.append(secHdr("&#x1F4C8;", "Executive Dashboard Summary",
                "Today / Week / Month at a Glance"));

        // Sales snapshot row
        sb.append("<div class=\"kpi-grid\">\n");
        sb.append(kpi("c-green", "Sales Today",   fmt(s.getTotalSalesToday()), "Real-time"));
        sb.append(kpi("c-blue",  "Sales This Week",  fmt(s.getTotalSalesWeek()), "Mon – today"));
        sb.append(kpi("c-purple","Sales This Month", fmt(s.getTotalSalesMonth()), "Month-to-date"));
        sb.append(kpi("c-green", "Period Total Revenue", fmt(s.getTotalRevenue()), "All sources"));
        sb.append(kpi("c-blue",  "Food Revenue",  fmt(s.getFoodRevenue()), "Orders + Food Res"));
        sb.append(kpi("c-purple","Event Revenue", fmt(s.getReservationRevenue()), "Event packages"));
        sb.append(kpi("c-amber", "Avg Transaction", fmt(s.getAverageOrderValue()), "Completed food txns"));
        sb.append(kpi("c-blue",  "Food Txns Completed", String.valueOf(s.getTotalOrders()), "Orders + Food Res"));
        sb.append(kpi("c-purple","Event Bookings", String.valueOf(s.getTotalReservations()), "Completed events"));
        sb.append("</div>\n");

        // All-time status
        int grand = s.getAllTimePendingTotal() + s.getAllTimeCompletedTotal() + s.getAllTimeCancelledTotal();
        sb.append("<p style=\"font-size:12px;font-weight:700;color:#64748b;margin-bottom:8px;margin-top:4px;\">ALL-TIME STATUS  (lifetime across all transaction types)</p>\n");
        sb.append("<div class=\"kpi-grid\">\n");
        sb.append(kpi("c-amber","All-Time Pending",   String.valueOf(s.getAllTimePendingTotal()),   ""));
        sb.append(kpi("c-green","All-Time Completed", String.valueOf(s.getAllTimeCompletedTotal()),  ""));
        sb.append(kpi("c-red",  "All-Time Cancelled", String.valueOf(s.getAllTimeCancelledTotal()),  ""));
        sb.append(kpi("c-blue", "Grand Total",        String.valueOf(grand), "All transactions ever"));
        sb.append("</div>\n");
        sb.append("</div>\n");
        return sb.toString();
    }

    // ── Section 2: Segments ──────────────────────────────────────────────────
    private String buildSegments(SalesReportModel.DashboardSummary s) {
        int rC = s.getRawOrderCompleted(),  rP = s.getRawOrderPending(),  rX = s.getRawOrderCancelled();
        int fC = s.getCompletedFoodReservations(), fP = s.getPendingFoodReservations(), fX = s.getCancelledFoodReservations();
        int eC = s.getCompletedReservations(), eP = s.getPendingReservations(), eX = s.getCancelledReservations();
        double rRev = s.getOrderRevenue(), fRev = s.getFoodReservationRevenue(), eRev = s.getReservationRevenue();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s2\">\n");
        sb.append(secHdr("&#x1F3AF;", "Segment Breakdown", "Period performance by transaction type"));
        sb.append("<div class=\"seg-grid\">\n");

        sb.append(segCard("s-orders", "&#x1F6D2; Regular Orders", rP, rC, rX, rRev));
        sb.append(segCard("s-foodres","&#x1F37D;&#xFE0F; Food Reservations", fP, fC, fX, fRev));
        sb.append(segCard("s-eventres","&#x1F4C5; Event Reservations", eP, eC, eX, eRev));

        sb.append("</div>\n");

        // Summary table
        int totP = rP+fP+eP, totC = rC+fC+eC, totX = rX+fX+eX;
        double totRev = rRev+fRev+eRev, totAvg = totC > 0 ? totRev/totC : 0;
        sb.append("<table style=\"margin-top:16px\">\n");
        sb.append("<thead><tr><th>Segment</th><th class=\"tc\">Pending</th><th class=\"tc\">Completed</th><th class=\"tc\">Cancelled</th><th class=\"tr\">Revenue (PHP)</th><th class=\"tr\">Avg / Txn (PHP)</th></tr></thead>\n");
        sb.append("<tbody>\n");
        sb.append(tr6("Regular Orders",       numS(rP), numS(rC), numS(rX), fmtTd(rRev), fmtTd(rC>0?rRev/rC:0)));
        sb.append(tr6("Food Reservations",    numS(fP), numS(fC), numS(fX), fmtTd(fRev), fmtTd(fC>0?fRev/fC:0)));
        sb.append(tr6("Event Reservations",   numS(eP), numS(eC), numS(eX), fmtTd(eRev), fmtTd(eC>0?eRev/eC:0)));
        sb.append("</tbody>\n<tfoot><tr><td>PERIOD TOTAL</td>");
        sb.append("<td class=\"tc\">").append(totP).append("</td>");
        sb.append("<td class=\"tc\">").append(totC).append("</td>");
        sb.append("<td class=\"tc\">").append(totX).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totRev)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totAvg)).append("</td></tr></tfoot>\n</table>\n");
        sb.append("</div>\n");
        return sb.toString();
    }

    // ── Section 3: Revenue Analysis ──────────────────────────────────────────
    private String buildRevenueAnalysis(SalesReportModel.DashboardSummary s) {
        double total = s.getTotalRevenue();
        double foodSub = s.getFoodRevenue();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s3\">\n");
        sb.append(secHdr("&#x1F4B0;", "Revenue Analysis", "Breakdown by source"));

        // Visual cards
        sb.append("<div class=\"rev3\">\n");
        sb.append("<div class=\"rev-card rc-order\">");
        sb.append("<div class=\"rev-lbl\">Regular Orders</div>");
        sb.append("<div class=\"rev-amt\">").append(fmt(s.getOrderRevenue())).append("</div>");
        sb.append("<div class=\"rev-pct\">").append(pctStr(s.getOrderRevenue(), total)).append(" of total</div></div>\n");

        sb.append("<div class=\"rev-card rc-food\">");
        sb.append("<div class=\"rev-lbl\">Food Reservations</div>");
        sb.append("<div class=\"rev-amt\">").append(fmt(s.getFoodReservationRevenue())).append("</div>");
        sb.append("<div class=\"rev-pct\">").append(pctStr(s.getFoodReservationRevenue(), total)).append(" of total</div></div>\n");

        sb.append("<div class=\"rev-card rc-event\">");
        sb.append("<div class=\"rev-lbl\">Event Reservations</div>");
        sb.append("<div class=\"rev-amt\">").append(fmt(s.getReservationRevenue())).append("</div>");
        sb.append("<div class=\"rev-pct\">").append(pctStr(s.getReservationRevenue(), total)).append(" of total</div></div>\n");
        sb.append("</div>\n");

        // Table
        sb.append("<table>\n<thead><tr><th>Revenue Source</th><th class=\"tc\">Transactions</th><th class=\"tr\">Amount (PHP)</th><th class=\"tr\">% of Total</th><th>Notes</th></tr></thead>\n<tbody>\n");
        sb.append(tr5c("Regular Orders",        numS(s.getRawOrderCompleted()),          fmtTd(s.getOrderRevenue()),          pctStr(s.getOrderRevenue(), total),          "Dine-in / Delivery orders"));
        sb.append(tr5c("Food Reservations",      numS(s.getCompletedFoodReservations()),  fmtTd(s.getFoodReservationRevenue()), pctStr(s.getFoodReservationRevenue(), total), "Food-type reservations"));
        sb.append("<tr style=\"background:#f0fdf4\"><td colspan=\"2\" style=\"font-style:italic;color:#16a34a;font-weight:600;\">&#x279C; Food Revenue Sub-Total</td>");
        sb.append("<td class=\"currency\">").append(fmt(foodSub)).append("</td><td class=\"tr\" style=\"color:#16a34a;\">").append(pctStr(foodSub, total)).append("</td><td style=\"font-size:11px;color:#64748b;\">Subject to ingredient + packaging costs</td></tr>\n");
        sb.append(tr5c("Event Reservations",     numS(s.getCompletedReservations()),      fmtTd(s.getReservationRevenue()),    pctStr(s.getReservationRevenue(), total),    "Venue / event packages — no food costs"));
        sb.append("</tbody>\n<tfoot><tr><td colspan=\"2\">GRAND TOTAL REVENUE</td>");
        sb.append("<td class=\"tr\">").append(fmt(total)).append("</td><td class=\"tr\">100.00%</td><td></td></tr></tfoot>\n</table>\n");
        sb.append("</div>\n");
        return sb.toString();
    }

    // ── Section 4: Order Sales ───────────────────────────────────────────────
    private String buildOrderSales(List<SalesReportModel.OrderSalesRow> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section page-break\" id=\"s4\">\n");
        sb.append(secHdr("&#x1F6D2;", "Order Sales Detail", "Daily breakdown of food transactions"));
        sb.append("<table>\n<thead><tr>");
        sb.append("<th>Date</th><th class=\"tc\">Regular Orders</th><th class=\"tc\">Food Reservations</th>");
        sb.append("<th class=\"tc\">Total Txns</th><th class=\"tr\">Revenue (PHP)</th><th class=\"tr\">Avg / Txn (PHP)</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        double totRev = 0; int totCnt = 0, totReg = 0, totFood = 0;
        for (SalesReportModel.OrderSalesRow r : rows) {
            int cnt = r.getOrderCount();
            double rev = r.getRevenue();
            sb.append("<tr><td class=\"hl\">").append(esc(r.getDate())).append("</td>");
            sb.append("<td class=\"tc\">").append(r.getRegularOrderCount()).append("</td>");
            sb.append("<td class=\"tc\">").append(r.getFoodResCount()).append("</td>");
            sb.append("<td class=\"tc\">").append(cnt).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(rev)).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(cnt > 0 ? rev / cnt : 0)).append("</td></tr>\n");
            totRev += rev; totCnt += cnt; totReg += r.getRegularOrderCount(); totFood += r.getFoodResCount();
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"6\" class=\"empty-row\">No order data for selected period</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td>TOTAL</td>");
        sb.append("<td class=\"tc\">").append(totReg).append("</td>");
        sb.append("<td class=\"tc\">").append(totFood).append("</td>");
        sb.append("<td class=\"tc\">").append(totCnt).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totRev)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totCnt > 0 ? totRev / totCnt : 0)).append("</td>");
        sb.append("</tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 5: Event Reservation Sales ───────────────────────────────────
    private String buildEventResSales(List<SalesReportModel.ReservationSalesRow> rows) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s5\">\n");
        sb.append(secHdr("&#x1F4C5;", "Event Reservation Sales", "Revenue by package"));
        sb.append("<table>\n<thead><tr>");
        sb.append("<th>#</th><th>Package Name</th><th class=\"tc\">Bookings</th>");
        sb.append("<th class=\"tr\">Revenue (PHP)</th><th class=\"tr\">Avg / Booking (PHP)</th><th class=\"tr\">% of Total</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        double total = rows.stream().mapToDouble(SalesReportModel.ReservationSalesRow::getRevenue).sum();
        int totBook = 0, rank = 1;
        for (SalesReportModel.ReservationSalesRow r : rows) {
            String medal = rank == 1 ? "&#x1F947;" : rank == 2 ? "&#x1F948;" : rank == 3 ? "&#x1F949;" : String.valueOf(rank);
            sb.append("<tr><td class=\"tc\">").append(medal).append("</td>");
            sb.append("<td class=\"hl\">").append(esc(r.getPackageName())).append("</td>");
            sb.append("<td class=\"tc\">").append(r.getBookings()).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getBookings() > 0 ? r.getRevenue() / r.getBookings() : 0)).append("</td>");
            sb.append("<td class=\"tr\">").append(pctStr(r.getRevenue(), total)).append("</td></tr>\n");
            totBook += r.getBookings(); rank++;
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"6\" class=\"empty-row\">No event reservation data for period</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td></td><td>TOTAL</td><td class=\"tc\">").append(totBook).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(total)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totBook > 0 ? total / totBook : 0)).append("</td>");
        sb.append("<td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 6: Products ──────────────────────────────────────────────────
    private String buildProducts(List<SalesReportModel.ProductPerformanceRow> rows) {
        double maxRev = rows.stream().mapToDouble(SalesReportModel.ProductPerformanceRow::getRevenue).max().orElse(1);
        double maxQty = rows.stream().mapToDouble(r -> r.getQuantitySold()).max().orElse(1);
        double totalRev = rows.stream().mapToDouble(SalesReportModel.ProductPerformanceRow::getRevenue).sum();
        int    totalQty = rows.stream().mapToInt(SalesReportModel.ProductPerformanceRow::getQuantitySold).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section page-break\" id=\"s6\">\n");
        sb.append(secHdr("&#x1F3C6;", "Product Performance", "Top-selling food items by revenue"));

        // Bar chart
        if (!rows.isEmpty()) {
            sb.append("<p style=\"font-size:12px;font-weight:700;color:#64748b;margin-bottom:10px;\">REVENUE VISUALIZATION</p>\n");
            sb.append("<div style=\"margin-bottom:18px\">\n");
            for (SalesReportModel.ProductPerformanceRow r : rows) {
                double pct = maxRev > 0 ? (r.getRevenue() / maxRev) * 100 : 0;
                sb.append("<div class=\"bar-row\"><div class=\"bar-lbl\">").append(esc(r.getFoodName())).append("</div>");
                sb.append("<div class=\"bar-track\"><div class=\"bar-fill bf-blue\" style=\"width:").append(String.format("%.1f", pct)).append("%\"></div></div>");
                sb.append("<div class=\"bar-val\">").append(fmt(r.getRevenue())).append("</div></div>\n");
            }
            sb.append("</div>\n");
        }

        // Table
        sb.append("<table>\n<thead><tr><th>#</th><th>Product Name</th><th class=\"tc\">Qty Sold</th>");
        sb.append("<th class=\"tr\">Revenue (PHP)</th><th class=\"tr\">% of Revenue</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        int rank = 1;
        for (SalesReportModel.ProductPerformanceRow r : rows) {
            String medal = rank == 1 ? "&#x1F947;" : rank == 2 ? "&#x1F948;" : rank == 3 ? "&#x1F949;" : String.valueOf(rank);
            sb.append("<tr><td class=\"tc\">").append(medal).append("</td>");
            sb.append("<td class=\"hl\">").append(esc(r.getFoodName())).append("</td>");
            sb.append("<td class=\"tc\">").append(r.getQuantitySold()).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getRevenue())).append("</td>");
            sb.append("<td class=\"tr\">").append(pctStr(r.getRevenue(), totalRev)).append("</td></tr>\n");
            rank++;
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"5\" class=\"empty-row\">No product data for period</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td></td><td>TOTAL</td><td class=\"tc\">").append(totalQty).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totalRev)).append("</td><td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 7: Payments ──────────────────────────────────────────────────
    private String buildPayments(List<SalesReportModel.PaymentMethodRow> rows) {
        double total = rows.stream().mapToDouble(SalesReportModel.PaymentMethodRow::getRevenue).sum();
        int    totTxn = rows.stream().mapToInt(SalesReportModel.PaymentMethodRow::getCount).sum();
        double maxRev = rows.stream().mapToDouble(SalesReportModel.PaymentMethodRow::getRevenue).max().orElse(1);

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s7\">\n");
        sb.append(secHdr("&#x1F4B3;", "Payment Method Analysis", "Transaction distribution by payment type"));

        // Visual bars
        if (!rows.isEmpty()) {
            sb.append("<div style=\"margin-bottom:18px\">\n");
            String[] colors = {"bf-blue","bf-green","bf-amber","bf-purple","bf-blue"};
            int ci = 0;
            for (SalesReportModel.PaymentMethodRow r : rows) {
                double pct = maxRev > 0 ? (r.getRevenue() / maxRev) * 100 : 0;
                sb.append("<div class=\"bar-row\"><div class=\"bar-lbl\">").append(esc(r.getPaymentMethod())).append("</div>");
                sb.append("<div class=\"bar-track\"><div class=\"bar-fill ").append(colors[ci % colors.length]).append("\" style=\"width:").append(String.format("%.1f", pct)).append("%\"></div></div>");
                sb.append("<div class=\"bar-val\">").append(pctStr(r.getRevenue(), total)).append("</div></div>\n");
                ci++;
            }
            sb.append("</div>\n");
        }

        sb.append("<table>\n<thead><tr><th>Payment Method</th><th class=\"tc\">Transactions</th>");
        sb.append("<th class=\"tr\">Revenue (PHP)</th><th class=\"tr\">Avg / Txn (PHP)</th><th class=\"tr\">% of Total</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        for (SalesReportModel.PaymentMethodRow r : rows) {
            sb.append("<tr><td class=\"hl\">").append(esc(r.getPaymentMethod())).append("</td>");
            sb.append("<td class=\"tc\">").append(r.getCount()).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getCount() > 0 ? r.getRevenue() / r.getCount() : 0)).append("</td>");
            sb.append("<td class=\"tr\">").append(pctStr(r.getRevenue(), total)).append("</td></tr>\n");
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"5\" class=\"empty-row\">No payment data for period</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td>TOTAL</td><td class=\"tc\">").append(totTxn).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(total)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(totTxn > 0 ? total / totTxn : 0)).append("</td>");
        sb.append("<td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 8: Ingredients ───────────────────────────────────────────────
    private String buildIngredients(List<SalesReportModel.IngredientCostRow> rows) {
        double total = rows.stream().mapToDouble(SalesReportModel.IngredientCostRow::getCost).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section page-break\" id=\"s8\">\n");
        sb.append(secHdr("&#x1F9C2;", "Ingredient Cost Report", "Cost of ingredients consumed in completed orders"));
        sb.append("<table>\n<thead><tr><th>Ingredient</th><th class=\"tr\">Used Qty</th><th>Unit</th>");
        sb.append("<th class=\"tr\">Est. Unit Cost (PHP)</th><th class=\"tr\">Total Cost (PHP)</th><th class=\"tr\">% of Cost</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        for (SalesReportModel.IngredientCostRow r : rows) {
            sb.append("<tr><td class=\"hl\">").append(esc(r.getIngredient())).append("</td>");
            sb.append("<td class=\"num\">").append(String.format("%.2f", r.getUsedQuantity())).append("</td>");
            sb.append("<td>").append(esc(r.getUnit())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getUsedQuantity() > 0 ? r.getCost() / r.getUsedQuantity() : 0)).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getCost())).append("</td>");
            sb.append("<td class=\"tr\">").append(pctStr(r.getCost(), total)).append("</td></tr>\n");
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"6\" class=\"empty-row\">No ingredient data — verify menu_ingredients table is populated</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td colspan=\"4\">TOTAL INGREDIENT COST</td><td class=\"tr\">").append(fmt(total)).append("</td><td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 9: Packaging ─────────────────────────────────────────────────
    private String buildPackaging(List<SalesReportModel.PackagingCostRow> rows) {
        double total = rows.stream().mapToDouble(SalesReportModel.PackagingCostRow::getCost).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s9\">\n");
        sb.append(secHdr("&#x1F4E6;", "Packaging Cost Report", "Cost of packaging materials used"));
        sb.append("<table>\n<thead><tr><th>Packaging Item</th><th class=\"tr\">Used Qty</th><th>Unit</th>");
        sb.append("<th class=\"tr\">Est. Unit Cost (PHP)</th><th class=\"tr\">Total Cost (PHP)</th><th class=\"tr\">% of Cost</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        for (SalesReportModel.PackagingCostRow r : rows) {
            sb.append("<tr><td class=\"hl\">").append(esc(r.getPackagingItem())).append("</td>");
            sb.append("<td class=\"num\">").append(String.format("%.2f", r.getUsedQuantity())).append("</td>");
            sb.append("<td>").append(esc(r.getUnit())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getUsedQuantity() > 0 ? r.getCost() / r.getUsedQuantity() : 0)).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getCost())).append("</td>");
            sb.append("<td class=\"tr\">").append(pctStr(r.getCost(), total)).append("</td></tr>\n");
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"6\" class=\"empty-row\">No packaging data — verify order_packaging / reservation_packaging tables</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td colspan=\"4\">TOTAL PACKAGING COST</td><td class=\"tr\">").append(fmt(total)).append("</td><td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    // ── Section 10: Gross Profit ──────────────────────────────────────────────
    private String buildGrossProfit(SalesReportModel.GrossProfit gp) {
        boolean profitable = gp.getGrossProfit() >= 0;
        double totDed = gp.getIngredientCost() + gp.getPackagingCost();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section page-break\" id=\"s10\">\n");
        sb.append(secHdr("&#x1F4B9;", "Gross Profit Analysis", "Food revenue vs costs — and additional event income"));

        sb.append("<div class=\"two-col\">\n");

        // Left: Profit block
        sb.append("<div class=\"profit-block\">\n");
        sb.append(pline("", "&#x1F4B5; Food Revenue", fmt(gp.getFoodRevenue()), ""));
        sb.append(pline("ded", "  (&minus;) Ingredient Cost", fmt(gp.getIngredientCost()), ""));
        sb.append(pline("ded", "  (&minus;) Packaging Cost", fmt(gp.getPackagingCost()), ""));
        sb.append("<div class=\"pline\" style=\"border-top:1px solid #334155;padding-top:8px;color:#94a3b8;font-size:12px;\">");
        sb.append("<span>Total Deductions</span><span class=\"pval\" style=\"color:#f87171;\">").append(fmt(totDed)).append("</span></div>\n");
        sb.append(pline("total", "= FOOD GROSS PROFIT", fmt(gp.getGrossProfit()), ""));
        sb.append("<div style=\"text-align:center;margin-top:10px;\">");
        sb.append("<div style=\"font-size:11px;color:#94a3b8;margin-bottom:5px;\">Gross Margin</div>");
        sb.append("<span class=\"margin-pill").append(profitable ? "" : " loss").append("\">").append(String.format("%.1f%%", gp.getGrossMarginPercent())).append("</span>");
        sb.append("</div>\n");

        // Event revenue separator
        sb.append("<div style=\"border-top:1px dashed #475569;margin-top:16px;padding-top:16px;\">\n");
        sb.append("<div style=\"font-size:11px;color:#64748b;margin-bottom:8px;\">ADDITIONAL INCOME (no direct food costs)</div>\n");
        sb.append(pline("event", "&#x1F4C5; Event Reservation Revenue", fmt(gp.getEventReservationRevenue()), ""));
        sb.append(pline("income","= TOTAL INCOME  (Food GP + Event Revenue)", fmt(gp.getTotalIncomeWithEvents()), ""));
        sb.append("</div>\n");
        sb.append("</div>\n"); // end profit-block

        // Right: breakdown table
        sb.append("<div>\n");
        sb.append("<p style=\"font-weight:700;font-size:13px;margin-bottom:12px;color:#1e293b;\">Cost Breakdown</p>\n");
        sb.append("<table>\n<thead><tr><th>Item</th><th class=\"tr\">Amount (PHP)</th><th class=\"tr\">% of Food Rev</th></tr></thead>\n<tbody>\n");
        sb.append("<tr><td>Food Revenue</td><td class=\"currency\">").append(fmt(gp.getFoodRevenue())).append("</td><td class=\"tr\">100.00%</td></tr>\n");
        sb.append("<tr><td style=\"color:#dc2626;\">(-) Ingredient Cost</td><td class=\"tr\" style=\"color:#dc2626;\">").append(fmt(gp.getIngredientCost())).append("</td><td class=\"tr\">").append(pctStr(gp.getIngredientCost(), gp.getFoodRevenue())).append("</td></tr>\n");
        sb.append("<tr><td style=\"color:#dc2626;\">(-) Packaging Cost</td><td class=\"tr\" style=\"color:#dc2626;\">").append(fmt(gp.getPackagingCost())).append("</td><td class=\"tr\">").append(pctStr(gp.getPackagingCost(), gp.getFoodRevenue())).append("</td></tr>\n");
        sb.append("</tbody>\n<tfoot>");
        sb.append("<tr><td>= Food Gross Profit</td><td class=\"tr\" style=\"color:").append(profitable?"#4ade80":"#f87171").append(";\">").append(fmt(gp.getGrossProfit())).append("</td>");
        sb.append("<td class=\"tr\">").append(String.format("%.2f%%", gp.getGrossMarginPercent())).append("</td></tr>");
        sb.append("</tfoot>\n</table>\n");
        sb.append("<table style=\"margin-top:12px\">\n<thead><tr><th>Other Income</th><th class=\"tr\">Amount (PHP)</th></tr></thead>\n<tbody>\n");
        sb.append("<tr><td>Event Reservation Revenue</td><td class=\"currency\">").append(fmt(gp.getEventReservationRevenue())).append("</td></tr>\n");
        sb.append("</tbody>\n<tfoot><tr><td>TOTAL INCOME</td><td class=\"tr\">").append(fmt(gp.getTotalIncomeWithEvents())).append("</td></tr></tfoot>\n</table>\n");
        sb.append("</div>\n");

        sb.append("</div>\n"); // end two-col
        sb.append("</div>\n");
        return sb.toString();
    }

    // ── Section 11: Reservation Status ───────────────────────────────────────
    private String buildResStatus(List<SalesReportModel.ReservationStatusRow> resStatus,
                                  List<SalesReportModel.ReservationStatusRow> foodResStatus) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section\" id=\"s11\">\n");
        sb.append(secHdr("&#x1F4CB;", "Reservation Status Report", "Event and food reservation status breakdown"));
        sb.append("<div class=\"two-col\">\n");

        // Event reservations
        sb.append("<div>\n<p style=\"font-weight:700;font-size:13px;margin-bottom:12px;color:#7c3aed;\">&#x1F4C5; Event Reservations</p>\n");
        int totEvent = resStatus == null ? 0 : resStatus.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        if (totEvent > 0) sb.append(statusBar(resStatus, totEvent));
        sb.append("<table>\n<thead><tr><th>Status</th><th class=\"tc\">Count</th><th class=\"tr\">% of Total</th></tr></thead>\n<tbody>\n");
        if (resStatus != null && !resStatus.isEmpty()) {
            for (SalesReportModel.ReservationStatusRow r : resStatus) {
                sb.append("<tr><td>").append(statusBadge(r.getStatus())).append("</td>");
                sb.append("<td class=\"tc\">").append(r.getCount()).append("</td>");
                sb.append("<td class=\"tr\">").append(pctStr(r.getCount(), totEvent)).append("</td></tr>\n");
            }
        } else {
            sb.append("<tr><td colspan=\"3\" class=\"empty-row\">No event reservation data</td></tr>\n");
        }
        sb.append("</tbody>\n<tfoot><tr><td>TOTAL</td><td class=\"tc\">").append(totEvent).append("</td><td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");

        // Food reservations
        sb.append("<div>\n<p style=\"font-weight:700;font-size:13px;margin-bottom:12px;color:#16a34a;\">&#x1F37D;&#xFE0F; Food Reservations</p>\n");
        int totFood = foodResStatus == null ? 0 : foodResStatus.stream().mapToInt(SalesReportModel.ReservationStatusRow::getCount).sum();
        if (totFood > 0) sb.append(statusBar(foodResStatus, totFood));
        sb.append("<table>\n<thead><tr><th>Status</th><th class=\"tc\">Count</th><th class=\"tr\">% of Total</th></tr></thead>\n<tbody>\n");
        if (foodResStatus != null && !foodResStatus.isEmpty()) {
            for (SalesReportModel.ReservationStatusRow r : foodResStatus) {
                sb.append("<tr><td>").append(statusBadge(r.getStatus())).append("</td>");
                sb.append("<td class=\"tc\">").append(r.getCount()).append("</td>");
                sb.append("<td class=\"tr\">").append(pctStr(r.getCount(), totFood)).append("</td></tr>\n");
            }
        } else {
            sb.append("<tr><td colspan=\"3\" class=\"empty-row\">No food reservation data</td></tr>\n");
        }
        sb.append("</tbody>\n<tfoot><tr><td>TOTAL</td><td class=\"tc\">").append(totFood).append("</td><td class=\"tr\">100.00%</td></tr></tfoot>\n</table>\n</div>\n");

        sb.append("</div>\n</div>\n");
        return sb.toString();
    }

    // ── Section 12: Monthly Trend ─────────────────────────────────────────────
    private String buildMonthlyTrend(List<SalesReportModel.MonthlyTrendRow> rows) {
        double maxTotal = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getTotalRevenue).max().orElse(1);
        double sumO  = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getOrderRevenue).sum();
        double sumFR = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getFoodReservationRevenue).sum();
        double sumER = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getEventReservationRevenue).sum();
        double sumT  = rows.stream().mapToDouble(SalesReportModel.MonthlyTrendRow::getTotalRevenue).sum();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"section page-break\" id=\"s12\">\n");
        sb.append(secHdr("&#x1F4C9;", "Monthly Revenue Trend", "Last 12 months — all revenue streams"));

        // Legend
        sb.append("<div class=\"trend-legend\">\n");
        sb.append("<div class=\"tleg\"><div class=\"tleg-dot\" style=\"background:#2563eb\"></div>Regular Orders</div>\n");
        sb.append("<div class=\"tleg\"><div class=\"tleg-dot\" style=\"background:#16a34a\"></div>Food Reservations</div>\n");
        sb.append("<div class=\"tleg\"><div class=\"tleg-dot\" style=\"background:#7c3aed\"></div>Event Reservations</div>\n");
        sb.append("</div>\n");

        // Stacked bar chart
        sb.append("<div style=\"margin-bottom:18px\">\n");
        for (SalesReportModel.MonthlyTrendRow r : rows) {
            double pO  = maxTotal > 0 ? (r.getOrderRevenue()            / maxTotal) * 100 : 0;
            double pFR = maxTotal > 0 ? (r.getFoodReservationRevenue()   / maxTotal) * 100 : 0;
            double pER = maxTotal > 0 ? (r.getEventReservationRevenue()  / maxTotal) * 100 : 0;
            sb.append("<div class=\"trend-row\">");
            sb.append("<div class=\"trend-lbl\">").append(esc(r.getMonth())).append("</div>");
            sb.append("<div class=\"trend-track\">");
            if (pO  > 0) sb.append("<div class=\"tf-orders\"  style=\"width:").append(String.format("%.1f", pO)).append("%\"></div>");
            if (pFR > 0) sb.append("<div class=\"tf-foodres\" style=\"width:").append(String.format("%.1f", pFR)).append("%\"></div>");
            if (pER > 0) sb.append("<div class=\"tf-event\"   style=\"width:").append(String.format("%.1f", pER)).append("%\"></div>");
            sb.append("</div>");
            sb.append("<div class=\"trend-total\">").append(fmt(r.getTotalRevenue())).append("</div></div>\n");
        }
        sb.append("</div>\n");

        // Table
        sb.append("<table>\n<thead><tr>");
        sb.append("<th>Month</th><th class=\"tr\">Regular Orders</th><th class=\"tr\">Food Res.</th>");
        sb.append("<th class=\"tr\">Food Total</th><th class=\"tr\">Event Res.</th><th class=\"tr\">Total Revenue (PHP)</th><th class=\"tr\">MoM Change</th>");
        sb.append("</tr></thead>\n<tbody>\n");

        double prev = 0;
        for (SalesReportModel.MonthlyTrendRow r : rows) {
            String mom = prev > 0
                    ? String.format("%+.2f%%", ((r.getTotalRevenue() - prev) / prev) * 100.0)
                    : "—";
            String momStyle = prev > 0 && r.getTotalRevenue() >= prev
                    ? "style=\"color:#16a34a;font-weight:600;\"" : "style=\"color:#dc2626;font-weight:600;\"";
            sb.append("<tr><td class=\"hl\">").append(esc(r.getMonth())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getOrderRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getFoodReservationRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getFoodRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getEventReservationRevenue())).append("</td>");
            sb.append("<td class=\"currency\">").append(fmt(r.getTotalRevenue())).append("</td>");
            sb.append("<td class=\"tr\" ").append(momStyle).append(">").append(mom).append("</td></tr>\n");
            prev = r.getTotalRevenue();
        }
        if (rows.isEmpty()) sb.append("<tr><td colspan=\"7\" class=\"empty-row\">No trend data available</td></tr>\n");

        sb.append("</tbody>\n<tfoot><tr><td>12-MONTH TOTAL</td>");
        sb.append("<td class=\"tr\">").append(fmt(sumO)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(sumFR)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(sumO + sumFR)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(sumER)).append("</td>");
        sb.append("<td class=\"tr\">").append(fmt(sumT)).append("</td><td></td></tr></tfoot>\n</table>\n</div>\n");
        return sb.toString();
    }

    private String buildFooter() {
        return "<div class=\"footer\">\n" +
                "  <p>" + esc(COMPANY) + " &nbsp;|&nbsp; Sales Report &nbsp;|&nbsp; Generated " + LocalDateTime.now().format(DTFMT) + "</p>\n" +
                "  <p style=\"margin-top:4px;\">This document is confidential and intended for internal use only.</p>\n" +
                "  <div class=\"no-print\" style=\"margin-top:14px;\">\n" +
                "    <button class=\"print-btn\" onclick=\"window.print()\">&#x1F5A8;&#xFE0F; Print / Save as PDF</button>\n" +
                "  </div>\n" +
                "</div>\n</div>\n</body>\n</html>\n";
    }

    // ─── HTML COMPONENT HELPERS ───────────────────────────────────────────────

    private String secHdr(String icon, String title, String badge) {
        return "<div class=\"sec-hdr\">" +
                "<span class=\"sec-icon\">" + icon + "</span>" +
                "<span class=\"sec-title\">" + esc(title) + "</span>" +
                "<span class=\"sec-badge\">" + esc(badge) + "</span>" +
                "</div>\n";
    }

    private String kpi(String color, String label, String value, String sub) {
        return "<div class=\"kpi-card " + color + "\">" +
                "<div class=\"kpi-lbl\">" + esc(label) + "</div>" +
                "<div class=\"kpi-val\">" + value + "</div>" +
                (sub.isEmpty() ? "" : "<div class=\"kpi-sub\">" + esc(sub) + "</div>") +
                "</div>\n";
    }

    private String segCard(String css, String title, int pending, int completed, int cancelled, double revenue) {
        int total = pending + completed + cancelled;
        double avg = completed > 0 ? revenue / completed : 0;
        return "<div class=\"seg " + css + "\">" +
                "<div class=\"seg-title\"><span>" + title + "</span></div>" +
                "<div class=\"seg-row\"><span>Pending</span><span class=\"sv\">" + pending + "</span></div>" +
                "<div class=\"seg-row\"><span>Completed</span><span class=\"sv\">" + completed + "</span></div>" +
                "<div class=\"seg-row\"><span>Cancelled</span><span class=\"sv\">" + cancelled + "</span></div>" +
                "<div class=\"seg-row\"><span>Total Txns</span><span class=\"sv\">" + total + "</span></div>" +
                "<div class=\"seg-rev\">" + fmt(revenue) + "</div>" +
                "<div class=\"seg-avg\">Avg / completed: " + fmt(avg) + "</div>" +
                "</div>\n";
    }

    private String statusBar(List<SalesReportModel.ReservationStatusRow> rows, int total) {
        int pending = 0, completed = 0, cancelled = 0;
        for (SalesReportModel.ReservationStatusRow r : rows) {
            switch (r.getStatus()) {
                case "Completed" -> completed = r.getCount();
                case "Cancelled" -> cancelled = r.getCount();
                default          -> pending   += r.getCount();
            }
        }
        double pp = total > 0 ? (pending   * 100.0) / total : 0;
        double cp = total > 0 ? (completed * 100.0) / total : 0;
        double xp = total > 0 ? (cancelled * 100.0) / total : 0;
        return "<div class=\"sbar-wrap\">" +
                "<div class=\"sbar\">" +
                "<div class=\"sb-p\" style=\"width:" + String.format("%.1f", pp) + "%\"></div>" +
                "<div class=\"sb-c\" style=\"width:" + String.format("%.1f", cp) + "%\"></div>" +
                "<div class=\"sb-x\" style=\"width:" + String.format("%.1f", xp) + "%\"></div>" +
                "</div>" +
                "<div class=\"sbar-legend\">" +
                "<span class=\"sl-p\">Pending " + pending + "</span>" +
                "<span class=\"sl-c\">Completed " + completed + "</span>" +
                "<span class=\"sl-x\">Cancelled " + cancelled + "</span>" +
                "</div></div>\n";
    }

    private String statusBadge(String status) {
        String css = switch (status) {
            case "Completed" -> "bg-green";
            case "Cancelled" -> "bg-red";
            case "Confirmed" -> "bg-blue";
            default          -> "bg-amber";
        };
        return "<span class=\"badge " + css + "\">" + esc(status) + "</span>";
    }

    private String pline(String type, String label, String value, String extra) {
        return "<div class=\"pline " + type + "\">" +
                "<span class=\"plbl\">" + label + "</span>" +
                "<span class=\"pval\">" + value + "</span>" +
                "</div>\n";
    }

    // Generic table row helpers
    private String tr6(String label, String v1, String v2, String v3, String rev, String avg) {
        return "<tr><td class=\"hl\">" + esc(label) + "</td><td class=\"tc\">" + v1 + "</td><td class=\"tc\">" + v2 + "</td><td class=\"tc\">" + v3 + "</td>" +
                "<td class=\"currency\">" + rev + "</td><td class=\"currency\">" + avg + "</td></tr>\n";
    }
    private String tr5c(String label, String txn, String rev, String pct, String note) {
        return "<tr><td class=\"hl\">" + esc(label) + "</td><td class=\"tc\">" + txn + "</td><td class=\"currency\">" + rev + "</td><td class=\"tr\">" + pct + "</td><td style=\"font-size:11px;color:#64748b;\">" + esc(note) + "</td></tr>\n";
    }

    // ─── FORMAT HELPERS ───────────────────────────────────────────────────────

    private String fmt(double v)             { return String.format("&#x20B1;%,.2f", v); }
    private String fmtTd(double v)           { return String.format("&#x20B1;%,.2f", v); }
    private String numS(int v)               { return String.valueOf(v); }
    private String pctStr(double p, double t){ return t > 0 ? String.format("%.2f%%", (p / t) * 100.0) : "0.00%"; }
    private String pctStr(int p, int t)      { return t > 0 ? String.format("%.2f%%", (p * 100.0) / t) : "0.00%"; }
    private String esc(String v) {
        if (v == null) return "";
        return v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}