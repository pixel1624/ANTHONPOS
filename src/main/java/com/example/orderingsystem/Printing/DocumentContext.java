package com.example.orderingsystem.Printing;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;


public class DocumentContext {

    /** "Order ID" for POS orders, "Reservation ID" for reservations. */
    public String idLabel = "Order ID";
    /** The numeric ID as text, or "PREVIEW" for an unsaved document. */
    public String documentId = "PREVIEW";
    public String invoiceNumber = "PREVIEW";

    public String recipientName = "";
    public String phone = "";
    public String address = "";
    /** "Delivery" for orders/food reservations, "Event" for event reservations. */
    public String contextWord = "Delivery";
    public String scheduledTime = "";
    public LocalDateTime dateTime = LocalDateTime.now();

    public String paymentMethod = "Cash";
    public String reference = "";

    /**
     * false (POS orders): Received / Change are shown for cash sales.
     * true (reservations): Amount Paid / Balance are shown instead, since
     * reservations can be paid in full or as a down payment.
     */
    public boolean showAmountPaidBalance = false;
    public double amountReceived; // cash tendered (orders) or amount paid so far (reservations)
    public double changeAmount;   // orders only
    public double balance;        // reservations only
    public double total;

    public String notes = "";
    public String itemsSectionLabel = "Order Details:";
    public String detailsBoxHeader  = "Order Details:";
    public String thankYouMessage   = "Thank You For Your Ordering!";

    /** Extra label/value rows shown under the customer info (receipt) and the details box (invoice). */
    public List<String[]> extraFields = new ArrayList<>();
    public List<ReceiptItem> items = new ArrayList<>();
}