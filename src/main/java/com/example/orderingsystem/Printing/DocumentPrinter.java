package com.example.orderingsystem.Printing;

import javafx.geometry.HPos;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.print.PageLayout;
import javafx.print.PageOrientation;
import javafx.print.Paper;
import javafx.print.Printer;
import javafx.print.PrinterJob;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.RowConstraints;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.scene.transform.Scale;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Builds and prints/previews Receipts and Sales Invoices for every part of
 * the app (POS orders, food reservations, event reservations).
 *
 * PAPER SIZING NOTE (read this if text ever looks tiny again):
 * Receipts are printed on a real 80mm thermal roll. Instead of constructing
 * a custom Paper from raw millimeters (which needs javafx.print.Unit — a
 * class that isn't reliably available across every JavaFX distribution),
 * this code asks the printer for its own list of supported paper sizes and
 * picks whichever one is closest to 80mm wide. That's the exact same paper
 * option you already select manually in your printer driver, so it should
 * already be registered there. If nothing close is found, it falls back to
 * whatever paper the printer currently has set as default — i.e. your
 * existing manual driver setting keeps working exactly as before.
 *
 * Previously everything was laid out against Paper.A4, and because the
 * receipt content (480pt / ~169mm wide) is much narrower than A4 (210mm) it
 * printed at full size there. Point that at an 80mm printer and the driver
 * has to squeeze the whole 169mm-wide page down to 80mm, taking every font
 * down with it — that's what made printouts unreadable. Sales Invoices are
 * still meant for a normal sheet printer / "Save as PDF", so those still
 * use A4.
 *
 * Each printed document shows a real VAT breakdown (VATable Sales /
 * VAT-Exempt Sales / VAT Amount / Total), computed per line item using that
 * food's own tax rate — set on its Recipe Costing ("Box Pricing & Final
 * Price") screen. Prices are treated as VAT-INCLUSIVE, same as a real POS
 * receipt: the price the customer sees already has tax baked in.
 */
public final class DocumentPrinter {

    private DocumentPrinter() {}

    // ── PAPER / SIZE CONSTANTS ───────────────────────────────────────────────

    private static final double MM_TO_PT = 72.0 / 25.4;

    /**
     * Your printer's roll is 80mm wide (see spec: 80mm paper, 80mm print
     * width). Most 80mm thermal printers still lose a couple mm on each
     * edge to hardware margins, so we design the actual CONTENT a little
     * narrower than the roll — 76mm — and let the print job's own hardware
     * margin handling take care of centering it. If your printouts have too
     * much blank margin, raise RECEIPT_PRINTABLE_WIDTH_MM (up to ~78); if
     * text gets clipped at the edges, lower it.
     */
    private static final double RECEIPT_PRINTABLE_WIDTH_MM = 76.0;

    /** The physical roll width itself — used to search the printer's supported papers. */
    private static final double RECEIPT_ROLL_WIDTH_MM = 80.0;

    /** How far off (in mm) a supported paper's width is still an acceptable 80mm match. */
    private static final double RECEIPT_PAPER_MATCH_TOLERANCE_MM = 15.0;

    /** Receipt content width, in points, matching the thermal roll. */
    public static final double RECEIPT_WIDTH = RECEIPT_PRINTABLE_WIDTH_MM * MM_TO_PT; // ≈ 215pt

    /** Sales Invoice is a normal full sheet document (A4 / PDF), unrelated to the thermal roll. */
    public static final double INVOICE_WIDTH = 960;

    /** Which physical paper a print job should target. */
    public enum PrintPaperType { THERMAL_80MM_RECEIPT, A4_SHEET }

    // ── PUBLIC ENTRY POINTS ─────────────────────────────────────────────────

    public static VBox buildReceiptNode(DocumentContext ctx) {
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("hh:mm a");
        String dateStr = ctx.dateTime.format(dateFmt);
        String timeStr = ctx.dateTime.format(timeFmt);

        VBox receipt = new VBox(5);
        receipt.setPadding(new Insets(12, 12, 12, 12));
        receipt.setPrefWidth(RECEIPT_WIDTH);
        receipt.setMaxWidth(RECEIPT_WIDTH);
        receipt.setStyle("-fx-background-color: white;");

        // HEADER
        VBox header = new VBox(2);
        header.setAlignment(Pos.CENTER);
        Label bizName = new Label(BusinessInfo.NAME);
        bizName.setFont(Font.font("System", FontWeight.BOLD, 16));
        bizName.setWrapText(true);
        bizName.setTextAlignment(TextAlignment.CENTER);
        Label bizAddr = new Label(BusinessInfo.ADDRESS);
        bizAddr.setFont(Font.font("System", FontWeight.BOLD, 10));
        bizAddr.setWrapText(true);
        bizAddr.setTextAlignment(TextAlignment.CENTER);
        Label bizContact = new Label(BusinessInfo.PHONE + "\n" + BusinessInfo.WEBSITE);
        bizContact.setFont(Font.font("System", FontWeight.BOLD, 10));
        bizContact.setTextAlignment(TextAlignment.CENTER);
        bizContact.setStyle("-fx-padding: 5 0 0 0;");
        header.getChildren().addAll(bizName, bizAddr, bizContact);
        if (notEmpty(BusinessInfo.TIN)) {
            Label tinLbl = new Label("TIN: " + BusinessInfo.TIN +
                    (BusinessInfo.VAT_REGISTERED ? "  •  VAT REG TP" : "  •  NON-VAT"));
            tinLbl.setFont(Font.font("System", FontWeight.BOLD, 9));
            tinLbl.setWrapText(true);
            tinLbl.setTextAlignment(TextAlignment.CENTER);
            tinLbl.setStyle("-fx-padding: 3 0 0 0;");
            header.getChildren().add(tinLbl);
        }
        receipt.getChildren().add(header);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // ID / INVOICE
        VBox idBox = new VBox(2);
        idBox.setAlignment(Pos.CENTER);
        idBox.getChildren().add(boldLabel(ctx.idLabel + ": " + ctx.documentId, 12));
        idBox.getChildren().add(boldLabel("Invoice: " + ctx.invoiceNumber, 12));
        receipt.getChildren().add(idBox);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // DATE / TIME
        HBox dateTimeRow = new HBox();
        dateTimeRow.setAlignment(Pos.CENTER);
        Label dateLbl = boldLabel(dateStr, 11);
        Label timeLbl = boldLabel(timeStr, 11);
        Region dtSpacer = new Region();
        HBox.setHgrow(dtSpacer, Priority.ALWAYS);
        dateTimeRow.getChildren().addAll(dateLbl, dtSpacer, timeLbl);
        receipt.getChildren().add(dateTimeRow);

        // CUSTOMER / CONTEXT INFO
        receipt.getChildren().add(infoRow("Customer:", ctx.recipientName, true));
        if (notEmpty(ctx.phone))
            receipt.getChildren().add(infoRow("Phone:", ctx.phone, false));
        if (notEmpty(ctx.address))
            receipt.getChildren().add(infoRow(ctx.contextWord + " Address:", ctx.address, false));
        if (notEmpty(ctx.scheduledTime))
            receipt.getChildren().add(infoRow(ctx.contextWord + " Time:", ctx.scheduledTime, false));
        for (String[] extra : ctx.extraFields)
            receipt.getChildren().add(infoRow(extra[0], extra[1], false));

        receipt.getChildren().add(dashedDivider(RECEIPT_WIDTH));

        // ITEMS TABLE
        Label sectionLabel = boldLabel(ctx.itemsSectionLabel, 12);
        sectionLabel.setMaxWidth(Double.MAX_VALUE);
        sectionLabel.setAlignment(Pos.CENTER);
        receipt.getChildren().add(sectionLabel);

        GridPane table = new GridPane();
        table.setHgap(4);
        table.setVgap(3);
        ColumnConstraints itemCol  = new ColumnConstraints(); itemCol.setPercentWidth(44);
        ColumnConstraints qtyCol   = new ColumnConstraints(); qtyCol.setPercentWidth(12); qtyCol.setHalignment(HPos.CENTER);
        ColumnConstraints priceCol = new ColumnConstraints(); priceCol.setPercentWidth(20); priceCol.setHalignment(HPos.RIGHT);
        ColumnConstraints amtCol   = new ColumnConstraints(); amtCol.setPercentWidth(24); amtCol.setHalignment(HPos.RIGHT);
        table.getColumnConstraints().addAll(itemCol, qtyCol, priceCol, amtCol);

        table.addRow(0, boldLabel("Item", 10), boldLabel("Qty", 10), boldLabel("Price", 10), boldLabel("Amount", 10));

        int row = 1;
        for (ReceiptItem ci : ctx.items) {
            Label nameLbl = new Label(ci.getName());
            nameLbl.setFont(Font.font("System", 11));
            nameLbl.setWrapText(true);

            Label qtyLbl = new Label(String.valueOf(ci.getQuantity()));
            qtyLbl.setFont(Font.font("System", 11));

            Label priceLbl = new Label(String.format("%,.2f", ci.getUnitPrice()));
            priceLbl.setFont(Font.font("System", 11));

            Label amtLbl = boldLabel(String.format("%,.2f", ci.getSubtotal()), 11);

            table.addRow(row++, nameLbl, qtyLbl, priceLbl, amtLbl);

            for (String note : ci.getNotes()) {
                Label noteLbl = new Label("  " + note);
                noteLbl.setFont(Font.font("System", 10));
                noteLbl.setStyle("-fx-text-fill: #444;");
                noteLbl.setWrapText(true);
                table.addRow(row++, noteLbl);
            }
        }
        receipt.getChildren().add(table);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // VAT BREAKDOWN + TOTAL
        VatBreakdown vb = computeVatBreakdown(ctx.items);

        if (vb.hasVat) {
            receipt.getChildren().add(rightAlignedRow("VATable Sales:", String.format("%,.2f", vb.vatableSales), 11));
            if (vb.hasExempt)
                receipt.getChildren().add(rightAlignedRow("VAT-Exempt Sales:", String.format("%,.2f", vb.vatExemptSales), 11));
            receipt.getChildren().add(rightAlignedRow("VAT Amount:", String.format("%,.2f", vb.vatAmount), 11));
            receipt.getChildren().add(dashedDivider(RECEIPT_WIDTH));
        }

        double grandTotal = vb.hasVat ? vb.totalSales : ctx.total;
        HBox totalRow = new HBox();
        totalRow.setAlignment(Pos.CENTER_RIGHT);
        totalRow.getChildren().add(boldLabel(
                (vb.hasVat ? "TOTAL (VAT Incl.):  " : "Total:  ") + String.format("%,.2f", grandTotal), 15));
        receipt.getChildren().add(totalRow);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // PAYMENT AMOUNT SUMMARY
        boolean isCash = "Cash".equalsIgnoreCase(ctx.paymentMethod);

        if (ctx.showAmountPaidBalance) {
            receipt.getChildren().add(rightAlignedRow("Amount Paid:", String.format("%,.2f", ctx.amountReceived), 12));
            receipt.getChildren().add(rightAlignedRow("Balance:", String.format("%,.2f", ctx.balance), 12));
            if (!isCash && notEmpty(ctx.reference))
                receipt.getChildren().add(centeredNote("GCash Reference: " + ctx.reference));
        } else if (isCash) {
            receipt.getChildren().add(rightAlignedRow("Received:", String.format("%,.2f", ctx.amountReceived), 12));
            receipt.getChildren().add(rightAlignedRow("Change:", String.format("%,.2f", ctx.changeAmount), 12));
        } else {
            receipt.getChildren().add(centeredNote("GCash Reference: " + ctx.reference));
        }

        if (notEmpty(ctx.notes)) {
            Label notesLbl = new Label("Note: " + ctx.notes);
            notesLbl.setFont(Font.font("System", 10));
            notesLbl.setStyle("-fx-text-fill: #555;");
            notesLbl.setWrapText(true);
            receipt.getChildren().add(notesLbl);
        }

        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // PAYMENT METHOD
        receipt.getChildren().add(infoRow("Payment Method:", ctx.paymentMethod, true));
        if (notEmpty(ctx.reference))
            receipt.getChildren().add(infoRow("Reference:", ctx.reference, false));

        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // BIR DISCLAIMER
        VBox birBox = new VBox(2);
        birBox.setAlignment(Pos.CENTER);
        Label birTitle = boldLabel("NOT VALID FOR BIR / TAX PURPOSES.", 11);
        birTitle.setWrapText(true);
        birTitle.setTextAlignment(TextAlignment.CENTER);
        Label birSub = new Label("This document is not a BIR-Authorized Sales Invoice");
        birSub.setFont(Font.font("System", 9));
        birSub.setWrapText(true);
        birSub.setTextAlignment(TextAlignment.CENTER);
        birSub.setStyle("-fx-text-fill: #333;");
        birBox.getChildren().addAll(birTitle, birSub);
        receipt.getChildren().add(birBox);

        receipt.getChildren().add(dashedDivider(RECEIPT_WIDTH));

        // FOOTER
        receipt.getChildren().add(footer(ctx.thankYouMessage));

        return receipt;
    }

    public static VBox buildSalesInvoiceNode(DocumentContext ctx) {
        // unchanged — this document targets a normal sheet printer / PDF, not the thermal roll
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        String dateStr = ctx.dateTime.format(dateFmt);

        VBox invoice = new VBox(14);
        invoice.setPadding(new Insets(30, 40, 30, 40));
        invoice.setPrefWidth(INVOICE_WIDTH);
        invoice.setMaxWidth(INVOICE_WIDTH);
        invoice.setStyle("-fx-background-color: white;");

        Label docTitle = new Label("Provisional Invoice");
        docTitle.setFont(Font.font("Serif", FontWeight.BOLD, 30));
        docTitle.setMaxWidth(Double.MAX_VALUE);
        docTitle.setAlignment(Pos.CENTER);
        invoice.getChildren().add(docTitle);

        HBox topRow = new HBox(30);
        VBox bizBox = new VBox(6);
        Label bizNameLbl = new Label(BusinessInfo.NAME);
        bizNameLbl.setFont(Font.font("Serif", FontWeight.BOLD, 24));
        bizNameLbl.setTextFill(Color.web("#c9973b"));
        bizBox.getChildren().add(bizNameLbl);
        bizBox.getChildren().add(labelValueRow("Address:", BusinessInfo.ADDRESS));
        bizBox.getChildren().add(labelValueRow("Phone:", BusinessInfo.PHONE));
        bizBox.getChildren().add(labelValueRow("Website:", BusinessInfo.WEBSITE));
        if (notEmpty(BusinessInfo.TIN))
            bizBox.getChildren().add(labelValueRow("TIN:",
                    BusinessInfo.TIN + (BusinessInfo.VAT_REGISTERED ? " (VAT Reg.)" : " (Non-VAT)")));
        HBox.setHgrow(bizBox, Priority.ALWAYS);

        GridPane metaGrid = new GridPane();
        metaGrid.setHgap(20);
        metaGrid.setVgap(6);
        ColumnConstraints metaLabelCol = new ColumnConstraints(); metaLabelCol.setHalignment(HPos.RIGHT);
        ColumnConstraints metaValueCol = new ColumnConstraints(); metaValueCol.setHalignment(HPos.LEFT);
        metaGrid.getColumnConstraints().addAll(metaLabelCol, metaValueCol);

        int mRow = 0;
        metaGrid.addRow(mRow++, plainLabel("Date:", 12), boldLabel(dateStr, 12));
        metaGrid.addRow(mRow++, plainLabel(ctx.idLabel + ":", 12), boldLabel("#" + ctx.documentId, 12));
        metaGrid.addRow(mRow++, plainLabel("Invoice #:", 12), boldLabel(ctx.invoiceNumber, 12));
        metaGrid.addRow(mRow++, plainLabel("Payment Method:", 12), boldLabel(ctx.paymentMethod, 12));
        metaGrid.addRow(mRow++, plainLabel("Payment Reference:", 12), boldLabel(orDash(ctx.reference), 12));

        topRow.getChildren().addAll(bizBox, metaGrid);
        invoice.getChildren().add(topRow);

        HBox barsRow = new HBox(20);

        VBox billToBox = new VBox(6);
        billToBox.getChildren().add(grayBar("Bill To:", INVOICE_WIDTH / 2 - 10));
        billToBox.getChildren().add(labelValueRow("Name:", ctx.recipientName));
        billToBox.getChildren().add(labelValueRow("Phone:", orDash(ctx.phone)));
        billToBox.getChildren().add(labelValueRow("Location:", orDash(ctx.address)));
        HBox.setHgrow(billToBox, Priority.ALWAYS);

        VBox detailsBox = new VBox(6);
        detailsBox.getChildren().add(grayBar(ctx.detailsBoxHeader, INVOICE_WIDTH / 2 - 10));
        detailsBox.getChildren().add(labelValueRow("Date of " + ctx.contextWord + ":", dateStr));
        detailsBox.getChildren().add(labelValueRow("Time of " + ctx.contextWord + ":", orDash(ctx.scheduledTime)));
        detailsBox.getChildren().add(labelValueRow("Location of " + ctx.contextWord + ":", orDash(ctx.address)));
        for (String[] extra : ctx.extraFields)
            detailsBox.getChildren().add(labelValueRow(extra[0], extra[1]));
        HBox.setHgrow(detailsBox, Priority.ALWAYS);

        barsRow.getChildren().addAll(billToBox, detailsBox);
        invoice.getChildren().add(barsRow);

        GridPane itemTable = new GridPane();
        itemTable.setHgap(10);
        itemTable.setVgap(6);

        ColumnConstraints cNo   = new ColumnConstraints(); cNo.setPercentWidth(6);  cNo.setHalignment(HPos.CENTER);
        ColumnConstraints cDesc = new ColumnConstraints(); cDesc.setPercentWidth(42);
        ColumnConstraints cQty  = new ColumnConstraints(); cQty.setPercentWidth(10); cQty.setHalignment(HPos.CENTER);
        ColumnConstraints cUnit = new ColumnConstraints(); cUnit.setPercentWidth(16); cUnit.setHalignment(HPos.RIGHT);
        ColumnConstraints cVat  = new ColumnConstraints(); cVat.setPercentWidth(8);  cVat.setHalignment(HPos.CENTER);
        ColumnConstraints cTot  = new ColumnConstraints(); cTot.setPercentWidth(18); cTot.setHalignment(HPos.RIGHT);
        itemTable.getColumnConstraints().addAll(cNo, cDesc, cQty, cUnit, cVat, cTot);

        Label hNo   = tableHeaderLabel("Item");
        Label hDesc = tableHeaderLabel("Description:");
        Label hQty  = tableHeaderLabel("Qty");
        Label hUnit = tableHeaderLabel("Unit Price");
        Label hVat  = tableHeaderLabel("VAT%");
        Label hTot  = tableHeaderLabel("Total");
        itemTable.addRow(0, hNo, hDesc, hQty, hUnit, hVat, hTot);
        for (Label h : List.of(hNo, hDesc, hQty, hUnit, hVat, hTot)) h.setMaxWidth(Double.MAX_VALUE);
        RowConstraints headerRowConstraints = new RowConstraints();
        headerRowConstraints.setMinHeight(30);
        itemTable.getRowConstraints().add(headerRowConstraints);

        int itemRow = 1;
        int itemNo = 1;
        for (ReceiptItem ci : ctx.items) {
            Label noLbl   = new Label(String.valueOf(itemNo++));
            Label descLbl = new Label(ci.getName());
            descLbl.setWrapText(true);
            Label qtyLbl  = new Label(String.valueOf(ci.getQuantity()));
            Label unitLbl = new Label(String.format("%,.2f", ci.getUnitPrice()));
            Label vatLbl  = new Label(ci.getTaxPercent() > 0 ? String.format("%.0f%%", ci.getTaxPercent()) : "—");
            Label totLbl  = new Label(String.format("%,.2f", ci.getSubtotal()));
            for (Label l : List.of(noLbl, descLbl, qtyLbl, unitLbl, vatLbl, totLbl)) l.setFont(Font.font("System", 12));
            itemTable.addRow(itemRow++, noLbl, descLbl, qtyLbl, unitLbl, vatLbl, totLbl);

            for (String note : ci.getNotes()) {
                Label noteLbl = new Label("    " + note);
                noteLbl.setFont(Font.font("System", 10));
                noteLbl.setStyle("-fx-text-fill: #555;");
                itemTable.add(noteLbl, 1, itemRow++);
            }
        }

        VBox tableWrapper = new VBox(itemTable);
        tableWrapper.setStyle("-fx-border-color:#111111; -fx-border-width:1;");
        tableWrapper.setPadding(new Insets(4));
        invoice.getChildren().add(tableWrapper);

        HBox bottomRow = new HBox(30);
        bottomRow.setAlignment(Pos.TOP_LEFT);

        VBox noteBox = new VBox(2);
        Label birTitle2 = boldLabel("Note: NOT VALID FOR BIR / TAX PURPOSES.", 14);
        Label birSub2 = smallLabel("This document is not a BIR-Authorized sales Invoice");
        noteBox.getChildren().addAll(birTitle2, birSub2);
        HBox.setHgrow(noteBox, Priority.ALWAYS);

        VatBreakdown vb = computeVatBreakdown(ctx.items);

        VBox totalsBox = new VBox(4);
        totalsBox.setAlignment(Pos.CENTER_RIGHT);
        if (vb.hasVat) {
            totalsBox.getChildren().add(smallRightRow("VATable Sales:", vb.vatableSales));
            if (vb.hasExempt) totalsBox.getChildren().add(smallRightRow("VAT-Exempt Sales:", vb.vatExemptSales));
            totalsBox.getChildren().add(smallRightRow("VAT Amount:", vb.vatAmount));
        }

        HBox totalBox = new HBox(10);
        totalBox.setAlignment(Pos.CENTER_RIGHT);
        double grandTotal = vb.hasVat ? vb.totalSales : ctx.total;
        Label totalCaption = boldLabel(vb.hasVat ? "Total (VAT Inclusive):" : "Total:", 13);
        Label totalValue = boldLabel(String.format("₱ %,.2f", grandTotal), 14);
        totalValue.setStyle("-fx-border-color:#111111; -fx-border-width:1.5; -fx-padding:4 14;");
        totalBox.getChildren().addAll(totalCaption, totalValue);
        totalsBox.getChildren().add(totalBox);

        bottomRow.getChildren().addAll(noteBox, totalsBox);
        invoice.getChildren().add(bottomRow);

        HBox payableRow = new HBox();
        payableRow.setAlignment(Pos.CENTER_RIGHT);
        VBox payableBox = new VBox(2);
        payableBox.setAlignment(Pos.CENTER_RIGHT);
        payableBox.getChildren().addAll(
                smallLabel("Make all checks payable to"),
                boldLabel(BusinessInfo.NAME, 12));
        payableRow.getChildren().add(payableBox);
        invoice.getChildren().add(payableRow);

        invoice.getChildren().add(footer(ctx.thankYouMessage));

        return invoice;
    }

    /**
     * Picks the printer's own supported paper size that's closest to the
     * 80mm thermal roll width. Falls back to the printer's current default
     * page layout (i.e. whatever you've already set manually in the driver)
     * if nothing close enough is found in the supported list.
     */
    private static Paper findThermalPaper(Printer printer) {
        double targetWidthPt = RECEIPT_ROLL_WIDTH_MM * MM_TO_PT;
        double toleranceyPt  = RECEIPT_PAPER_MATCH_TOLERANCE_MM * MM_TO_PT;

        Paper best = null;
        double bestDiff = Double.MAX_VALUE;

        try {
            for (Paper p : printer.getPrinterAttributes().getSupportedPapers()) {
                double diff = Math.abs(p.getWidth() - targetWidthPt);
                if (diff < bestDiff) {
                    bestDiff = diff;
                    best = p;
                }
            }
        } catch (Exception ignored) {
            // Some printer/driver combos can throw here; just fall through to the default below.
        }

        if (best != null && bestDiff <= toleranceyPt) {
            return best;
        }
        // Nothing close enough registered — use whatever's already configured as default
        // (this matches your existing manual driver setup).
        return printer.getDefaultPageLayout().getPaper();
    }

    /**
     * Opens a preview window for any printable JavaFX node (Receipt or Sales
     * Invoice). The Print button opens the OS print dialog. For thermal
     * receipts, the print job targets the printer's own registered 80mm
     * paper size (see findThermalPaper above), so the driver never has to
     * shrink the page down. For invoices, it still uses A4, and
     * macOS/Windows "Save as PDF" / "Microsoft Print to PDF" still works
     * the same way from that dialog.
     */
    public static void showPrintableDocument(Region documentNode, String windowTitle,
                                             double prefContentWidth, PrintPaperType paperType) {

        Stage previewStage = new Stage();
        previewStage.initModality(Modality.APPLICATION_MODAL);
        previewStage.setTitle(windowTitle);
        previewStage.setResizable(true);

        ScrollPane scrollPane = new ScrollPane(documentNode);
        scrollPane.setFitToWidth(prefContentWidth <= 600);
        scrollPane.setStyle("-fx-background: #e5e7eb; -fx-background-color: #e5e7eb;");
        scrollPane.setPrefWidth(Math.min(prefContentWidth + 60, 1040));
        scrollPane.setPrefHeight(800);

        Button printBtn = new Button("🖨  Print / Save as PDF");
        printBtn.setStyle(
                "-fx-background-color: #1d1d1d; -fx-text-fill: white; " +
                        "-fx-font-size: 14px; -fx-font-weight: bold; " +
                        "-fx-background-radius: 8; -fx-cursor: hand; -fx-padding: 10 28;");
        printBtn.setOnAction(e -> {
            PrinterJob job = PrinterJob.createPrinterJob();
            if (job == null) {
                new Alert(Alert.AlertType.ERROR, "No printer found on this system.").show();
                return;
            }

            Printer printer = job.getPrinter();
            PageLayout pageLayout;

            if (paperType == PrintPaperType.THERMAL_80MM_RECEIPT) {
                Paper thermalPaper = findThermalPaper(printer);
                pageLayout = printer.createPageLayout(
                        thermalPaper, PageOrientation.PORTRAIT, Printer.MarginType.HARDWARE_MINIMUM);
            } else {
                pageLayout = printer.createPageLayout(
                        Paper.A4, PageOrientation.PORTRAIT, Printer.MarginType.DEFAULT);
            }
            job.getJobSettings().setPageLayout(pageLayout);

            Stage ownerStage = (Stage) printBtn.getScene().getWindow();
            if (job.showPrintDialog(ownerStage)) {
                double nodeWidth = documentNode.getBoundsInParent().getWidth();
                double scaleX = pageLayout.getPrintableWidth() / nodeWidth;
                // Correct in either direction now (not just shrink) so the
                // content always matches the printable area exactly.
                if (Math.abs(scaleX - 1.0) > 0.01) {
                    documentNode.getTransforms().add(new Scale(scaleX, scaleX));
                }

                boolean printed = job.printPage(documentNode);

                if (printed) {
                    job.endJob();
                    previewStage.close();
                    Alert ok = new Alert(Alert.AlertType.INFORMATION);
                    ok.setTitle("Done");
                    ok.setHeaderText(null);
                    ok.setContentText("Document sent successfully!\n\n" +
                            "Tip: choose \"Save as PDF\" (macOS) or \"Microsoft Print to PDF\" (Windows) " +
                            "in the print dialog's printer list to save a PDF file instead of printing on paper.");
                    ok.showAndWait();
                } else {
                    new Alert(Alert.AlertType.ERROR, "Printing failed. Please try again.").show();
                }
            }
        });

        Button closeBtn = new Button("✕  Close");
        closeBtn.setStyle(
                "-fx-background-color: #e5e7eb; -fx-text-fill: #374151; " +
                        "-fx-font-size: 13px; -fx-background-radius: 8; " +
                        "-fx-cursor: hand; -fx-padding: 10 20;");
        closeBtn.setOnAction(e -> previewStage.close());

        HBox btnRow = new HBox(12, printBtn, closeBtn);
        btnRow.setAlignment(Pos.CENTER);
        btnRow.setPadding(new Insets(12, 16, 16, 16));
        btnRow.setStyle("-fx-background-color: #f9fafb; -fx-border-color: #e5e7eb; -fx-border-width: 1 0 0 0;");

        VBox root = new VBox(scrollPane, btnRow);
        VBox.setVgrow(scrollPane, Priority.ALWAYS);

        Scene scene = new Scene(root, Math.min(prefContentWidth + 60, 1040), 860);
        previewStage.setScene(scene);
        previewStage.show();
    }

    // ── VAT CALCULATION ──────────────────────────────────────────────────────

    private static final class VatBreakdown {
        double vatableSales;
        double vatExemptSales;
        double vatAmount;
        double totalSales;
        boolean hasVat;
        boolean hasExempt;
    }

    private static VatBreakdown computeVatBreakdown(List<ReceiptItem> items) {
        VatBreakdown vb = new VatBreakdown();
        for (ReceiptItem item : items) {
            double gross = item.getSubtotal();
            double rate  = item.getTaxPercent();
            if (rate > 0) {
                double net = gross / (1 + rate / 100.0);
                double vat = gross - net;
                vb.vatableSales += net;
                vb.vatAmount    += vat;
            } else {
                vb.vatExemptSales += gross;
            }
        }
        vb.vatableSales   = round2(vb.vatableSales);
        vb.vatExemptSales = round2(vb.vatExemptSales);
        vb.vatAmount      = round2(vb.vatAmount);
        vb.totalSales     = round2(vb.vatableSales + vb.vatAmount + vb.vatExemptSales);
        vb.hasVat    = vb.vatAmount > 0.004;
        vb.hasExempt = vb.vatExemptSales > 0.004;
        return vb;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    // ── SMALL BUILDER HELPERS ────────────────────────────────────────────────

    private static boolean notEmpty(String s) { return s != null && !s.isEmpty(); }
    private static String orDash(String s) { return notEmpty(s) ? s : "-"; }

    private static Label centeredNote(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("System", 10));
        l.setMaxWidth(Double.MAX_VALUE);
        l.setWrapText(true);
        l.setAlignment(Pos.CENTER);
        l.setTextAlignment(TextAlignment.CENTER);
        return l;
    }

    private static VBox footer(String thankYouMessage) {
        VBox footer = new VBox(3);
        footer.setAlignment(Pos.CENTER);
        Label contact1 = smallLabel("Questions about this invoice? Contact:");
        Label contact2 = smallLabel(BusinessInfo.CONTACT_NAME + ", " + BusinessInfo.CONTACT_PHONE);
        Label contact3 = smallLabel(BusinessInfo.CONTACT_EMAIL);
        Label thankYou = boldLabel(thankYouMessage, 12);
        thankYou.setWrapText(true);
        thankYou.setTextAlignment(TextAlignment.CENTER);
        footer.getChildren().addAll(contact1, contact2, contact3, thankYou);
        return footer;
    }

    private static Label boldLabel(String text, double size) {
        Label l = new Label(text);
        l.setFont(Font.font("System", FontWeight.BOLD, size));
        return l;
    }

    private static Label plainLabel(String text, double size) {
        Label l = new Label(text);
        l.setFont(Font.font("System", size));
        return l;
    }

    private static Label smallLabel(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("System", 9));
        l.setStyle("-fx-text-fill: #333;");
        l.setWrapText(true);
        l.setTextAlignment(TextAlignment.CENTER);
        return l;
    }

    private static HBox infoRow(String label, String value, boolean boldValue) {
        HBox row = new HBox(4);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 11));
        Label v = boldValue ? boldLabel(value, 11) : new Label(value);
        if (!boldValue) v.setFont(Font.font("System", 11));
        v.setWrapText(true);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        row.getChildren().addAll(l, spacer, v);
        return row;
    }

    private static HBox labelValueRow(String label, String value) {
        HBox row = new HBox(6);
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 12));
        Label v = boldLabel(value, 12);
        v.setWrapText(true);
        row.getChildren().addAll(l, v);
        return row;
    }

    private static HBox rightAlignedRow(String label, String value, double size) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_RIGHT);
        Label l = new Label(label + "  ");
        l.setFont(Font.font("System", size));
        Label v = boldLabel(value, size);
        row.getChildren().addAll(l, v);
        return row;
    }

    private static HBox smallRightRow(String label, double value) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_RIGHT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 12));
        l.setStyle("-fx-text-fill:#444;");
        Label v = new Label(String.format("₱ %,.2f", value));
        v.setFont(Font.font("System", FontWeight.BOLD, 12));
        row.getChildren().addAll(l, v);
        return row;
    }

    private static Label grayBar(String text, double width) {
        Label bar = new Label(text);
        bar.setFont(Font.font("System", FontWeight.BOLD, 13));
        bar.setTextFill(Color.WHITE);
        bar.setStyle("-fx-background-color:#9ca3af;");
        bar.setPadding(new Insets(6, 10, 6, 10));
        bar.setPrefWidth(width);
        bar.setMaxWidth(width);
        return bar;
    }

    private static Label tableHeaderLabel(String text) {
        Label l = new Label(text);
        l.setFont(Font.font("System", FontWeight.BOLD, 12));
        l.setTextFill(Color.WHITE);
        l.setStyle("-fx-background-color:#9ca3af;");
        l.setPadding(new Insets(6, 6, 6, 6));
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER_LEFT);
        return l;
    }

    private static Line solidDivider(double width) {
        Line line = new Line(0, 0, width, 0);
        line.setStrokeWidth(2);
        line.setStroke(Color.web("#111111"));
        return line;
    }

    private static Line dashedDivider(double width) {
        Line line = new Line(0, 0, width, 0);
        line.setStrokeWidth(2);
        line.setStroke(Color.web("#555555"));
        line.getStrokeDashArray().addAll(4.0, 4.0);
        return line;
    }
}