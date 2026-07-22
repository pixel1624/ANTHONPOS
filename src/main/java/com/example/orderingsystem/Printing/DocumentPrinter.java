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
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Builds and prints/previews Receipts and Sales Invoices for every part of
 * the app (POS orders, food reservations, event reservations).
 *
 * Each printed document now shows a real VAT breakdown (VATable Sales /
 * VAT-Exempt Sales / VAT Amount / Total), computed per line item using that
 * food's own tax rate — set on its Recipe Costing ("Box Pricing & Final
 * Price") screen. Prices are treated as VAT-INCLUSIVE, same as a real POS
 * receipt: the price the customer sees already has tax baked in.
 */
public final class DocumentPrinter {

    private DocumentPrinter() {}

    private static final double RECEIPT_WIDTH = 480;
    private static final double INVOICE_WIDTH = 960;

    // ── PUBLIC ENTRY POINTS ─────────────────────────────────────────────────

    public static VBox buildReceiptNode(DocumentContext ctx) {
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("MM/dd/yyyy");
        DateTimeFormatter timeFmt = DateTimeFormatter.ofPattern("hh:mm a");
        String dateStr = ctx.dateTime.format(dateFmt);
        String timeStr = ctx.dateTime.format(timeFmt);

        VBox receipt = new VBox(6);
        receipt.setPadding(new Insets(24, 28, 24, 28));
        receipt.setPrefWidth(RECEIPT_WIDTH);
        receipt.setMaxWidth(RECEIPT_WIDTH);
        receipt.setStyle("-fx-background-color: white;");

        // HEADER
        VBox header = new VBox(2);
        header.setAlignment(Pos.CENTER);
        Label bizName = new Label(BusinessInfo.NAME);
        bizName.setFont(Font.font("System", FontWeight.BOLD, 18));
        Label bizAddr = new Label(BusinessInfo.ADDRESS);
        bizAddr.setFont(Font.font("System", FontWeight.BOLD, 12));
        Label bizContact = new Label(BusinessInfo.PHONE + "\n" + BusinessInfo.WEBSITE);
        bizContact.setFont(Font.font("System", FontWeight.BOLD, 12));
        bizContact.setTextAlignment(TextAlignment.CENTER);
        bizContact.setStyle("-fx-padding: 6 0 0 0;");
        header.getChildren().addAll(bizName, bizAddr, bizContact);
        if (notEmpty(BusinessInfo.TIN)) {
            Label tinLbl = new Label("TIN: " + BusinessInfo.TIN +
                    (BusinessInfo.VAT_REGISTERED ? "   •   VAT REG TP" : "   •   NON-VAT"));
            tinLbl.setFont(Font.font("System", FontWeight.BOLD, 11));
            tinLbl.setStyle("-fx-padding: 4 0 0 0;");
            header.getChildren().add(tinLbl);
        }
        receipt.getChildren().add(header);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // ID / INVOICE
        HBox idRow = new HBox();
        idRow.setAlignment(Pos.CENTER);
        Label idLbl = boldLabel(ctx.idLabel + ": " + ctx.documentId, 13);
        Label invoiceLbl = boldLabel("Invoice: " + ctx.invoiceNumber, 13);
        Region idSpacer = new Region();
        HBox.setHgrow(idSpacer, Priority.ALWAYS);
        idRow.getChildren().addAll(idLbl, idSpacer, invoiceLbl);
        receipt.getChildren().add(idRow);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // DATE / TIME
        HBox dateTimeRow = new HBox();
        dateTimeRow.setAlignment(Pos.CENTER);
        Label dateLbl = boldLabel("Date: " + dateStr, 14);
        Label timeLbl = boldLabel("Time: " + timeStr, 14);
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
        Label sectionLabel = boldLabel(ctx.itemsSectionLabel, 13);
        sectionLabel.setMaxWidth(Double.MAX_VALUE);
        sectionLabel.setAlignment(Pos.CENTER);
        receipt.getChildren().add(sectionLabel);

        GridPane table = new GridPane();
        table.setHgap(6);
        table.setVgap(3);
        ColumnConstraints itemCol  = new ColumnConstraints(); itemCol.setPercentWidth(46);
        ColumnConstraints qtyCol   = new ColumnConstraints(); qtyCol.setPercentWidth(12); qtyCol.setHalignment(HPos.CENTER);
        ColumnConstraints priceCol = new ColumnConstraints(); priceCol.setPercentWidth(20); priceCol.setHalignment(HPos.RIGHT);
        ColumnConstraints amtCol   = new ColumnConstraints(); amtCol.setPercentWidth(22); amtCol.setHalignment(HPos.RIGHT);
        table.getColumnConstraints().addAll(itemCol, qtyCol, priceCol, amtCol);

        table.addRow(0, boldLabel("Item", 12), boldLabel("Qty", 12), boldLabel("Price", 12), boldLabel("Amount", 12));

        int row = 1;
        for (ReceiptItem ci : ctx.items) {
            Label nameLbl = new Label(ci.getName());
            nameLbl.setFont(Font.font("System", 12));
            nameLbl.setWrapText(true);

            Label qtyLbl = new Label(String.valueOf(ci.getQuantity()));
            qtyLbl.setFont(Font.font("System", 12));

            Label priceLbl = new Label(String.format("%,.2f", ci.getUnitPrice()));
            priceLbl.setFont(Font.font("System", 12));

            Label amtLbl = boldLabel(String.format("%,.2f", ci.getSubtotal()), 12);

            table.addRow(row++, nameLbl, qtyLbl, priceLbl, amtLbl);

            for (String note : ci.getNotes()) {
                Label noteLbl = new Label("    " + note);
                noteLbl.setFont(Font.font("System", 11));
                noteLbl.setStyle("-fx-text-fill: #444;");
                table.addRow(row++, noteLbl);
            }
        }
        receipt.getChildren().add(table);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // VAT BREAKDOWN + TOTAL
        VatBreakdown vb = computeVatBreakdown(ctx.items);

        if (vb.hasVat) {
            receipt.getChildren().add(rightAlignedRow("VATable Sales:", String.format("%,.2f", vb.vatableSales)));
            if (vb.hasExempt)
                receipt.getChildren().add(rightAlignedRow("VAT-Exempt Sales:", String.format("%,.2f", vb.vatExemptSales)));
            receipt.getChildren().add(rightAlignedRow("VAT Amount:", String.format("%,.2f", vb.vatAmount)));
            receipt.getChildren().add(dashedDivider(RECEIPT_WIDTH));
        }

        double grandTotal = vb.hasVat ? vb.totalSales : ctx.total;
        HBox totalRow = new HBox();
        totalRow.setAlignment(Pos.CENTER_RIGHT);
        totalRow.getChildren().add(boldLabel(
                (vb.hasVat ? "TOTAL (VAT Inclusive):  " : "Total:  ") + String.format("%,.2f", grandTotal), 14));
        receipt.getChildren().add(totalRow);
        receipt.getChildren().add(solidDivider(RECEIPT_WIDTH));

        // PAYMENT AMOUNT SUMMARY
        boolean isCash = "Cash".equalsIgnoreCase(ctx.paymentMethod);

        if (ctx.showAmountPaidBalance) {
            receipt.getChildren().add(rightAlignedRow("Amount Paid:", String.format("%,.2f", ctx.amountReceived)));
            receipt.getChildren().add(rightAlignedRow("Balance:", String.format("%,.2f", ctx.balance)));
            if (!isCash && notEmpty(ctx.reference))
                receipt.getChildren().add(centeredNote("GCash Reference: " + ctx.reference));
        } else if (isCash) {
            receipt.getChildren().add(rightAlignedRow("Received:", String.format("%,.2f", ctx.amountReceived)));
            receipt.getChildren().add(rightAlignedRow("Change:", String.format("%,.2f", ctx.changeAmount)));
        } else {
            receipt.getChildren().add(centeredNote("GCash Reference: " + ctx.reference));
        }

        if (notEmpty(ctx.notes)) {
            Label notesLbl = new Label("Note: " + ctx.notes);
            notesLbl.setFont(Font.font("System", 11));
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
        Label birTitle = boldLabel("Note: NOT VALID FOR BIR /\nTAX PURPOSES.", 14);
        birTitle.setTextAlignment(TextAlignment.CENTER);
        Label birSub = new Label("This document is not a BIR-Authorized sales Invoice");
        birSub.setFont(Font.font("System", 11));
        birSub.setStyle("-fx-text-fill: #333;");
        birBox.getChildren().addAll(birTitle, birSub);
        receipt.getChildren().add(birBox);

        receipt.getChildren().add(dashedDivider(RECEIPT_WIDTH));

        // FOOTER
        receipt.getChildren().add(footer(ctx.thankYouMessage));

        return receipt;
    }

    public static VBox buildSalesInvoiceNode(DocumentContext ctx) {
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

        // BUSINESS INFO + META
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

        // BILL TO / DETAILS BARS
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

        // ITEM TABLE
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

        // NOTE + VAT BREAKDOWN + TOTAL
        HBox bottomRow = new HBox(30);
        bottomRow.setAlignment(Pos.TOP_LEFT);

        VBox noteBox = new VBox(2);
        Label birTitle = boldLabel("Note: NOT VALID FOR BIR / TAX PURPOSES.", 14);
        Label birSub = smallLabel("This document is not a BIR-Authorized sales Invoice");
        noteBox.getChildren().addAll(birTitle, birSub);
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

        // PAYABLE TO
        HBox payableRow = new HBox();
        payableRow.setAlignment(Pos.CENTER_RIGHT);
        VBox payableBox = new VBox(2);
        payableBox.setAlignment(Pos.CENTER_RIGHT);
        payableBox.getChildren().addAll(
                smallLabel("Make all checks payable to"),
                boldLabel(BusinessInfo.NAME, 12));
        payableRow.getChildren().add(payableBox);
        invoice.getChildren().add(payableRow);

        // FOOTER
        invoice.getChildren().add(footer(ctx.thankYouMessage));

        return invoice;
    }

    /**
     * Opens a preview window for any printable JavaFX node (Receipt or Sales
     * Invoice). The Print button opens the OS print dialog, which on macOS
     * and Windows includes a built-in "Save as PDF" / "Microsoft Print to
     * PDF" option — this is how PDF generation is achieved without extra
     * libraries or the javafx.web module.
     */
    public static void showPrintableDocument(Region documentNode, String windowTitle, double prefContentWidth) {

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
            PageLayout pageLayout = printer.createPageLayout(
                    Paper.A4,
                    PageOrientation.PORTRAIT,
                    Printer.MarginType.DEFAULT);
            job.getJobSettings().setPageLayout(pageLayout);

            Stage ownerStage = (Stage) printBtn.getScene().getWindow();
            if (job.showPrintDialog(ownerStage)) {
                double scaleX = pageLayout.getPrintableWidth() / documentNode.getBoundsInParent().getWidth();
                if (scaleX > 0 && scaleX < 1) {
                    documentNode.getTransforms().add(new javafx.scene.transform.Scale(scaleX, scaleX));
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

    /**
     * Splits item subtotals into VATable / VAT-Exempt sales using each food's
     * own tax rate (set on that food's Recipe Costing / Box Pricing screen).
     * Item subtotals are treated as VAT-INCLUSIVE — the price shown to the
     * customer already has tax baked in, exactly like a real POS receipt.
     */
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
        l.setFont(Font.font("System", 11));
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(Pos.CENTER);
        return l;
    }

    private static VBox footer(String thankYouMessage) {
        VBox footer = new VBox(3);
        footer.setAlignment(Pos.CENTER);
        Label contact1 = smallLabel("If you have any questions about this invoice, please contact");
        Label contact2 = smallLabel(BusinessInfo.CONTACT_NAME + ", Phone " + BusinessInfo.CONTACT_PHONE + ", " + BusinessInfo.CONTACT_EMAIL);
        Label thankYou = boldLabel(thankYouMessage, 13);
        footer.getChildren().addAll(contact1, contact2, thankYou);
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
        l.setFont(Font.font("System", 11));
        l.setStyle("-fx-text-fill: #333;");
        return l;
    }

    private static HBox infoRow(String label, String value, boolean boldValue) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_LEFT);
        Label l = new Label(label);
        l.setFont(Font.font("System", 12));
        Label v = boldValue ? boldLabel(value, 12) : new Label(value);
        if (!boldValue) v.setFont(Font.font("System", 12));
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

    private static HBox rightAlignedRow(String label, String value) {
        HBox row = new HBox();
        row.setAlignment(Pos.CENTER_RIGHT);
        Label l = new Label(label + "  ");
        l.setFont(Font.font("System", 13));
        Label v = boldLabel(value, 13);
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