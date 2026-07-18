package com.example.orderingsystem.Printing;

import java.util.ArrayList;
import java.util.List;


public class ReceiptItem {

    private final String name;
    private final int quantity;
    private final double unitPrice;
    private final double subtotal;
    private final List<String> notes; // indented sub-lines: packaging, chosen dishes, etc.

    public ReceiptItem(String name, int quantity, double unitPrice, double subtotal) {
        this(name, quantity, unitPrice, subtotal, new ArrayList<>());
    }

    public ReceiptItem(String name, int quantity, double unitPrice, double subtotal, List<String> notes) {
        this.name      = name;
        this.quantity  = quantity;
        this.unitPrice = unitPrice;
        this.subtotal  = subtotal;
        this.notes     = notes != null ? notes : new ArrayList<>();
    }

    public String getName()        { return name; }
    public int getQuantity()       { return quantity; }
    public double getUnitPrice()   { return unitPrice; }
    public double getSubtotal()    { return subtotal; }
    public List<String> getNotes() { return notes; }
    public boolean hasNotes()      { return !notes.isEmpty(); }
}
