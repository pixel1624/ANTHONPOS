package com.example.orderingsystem.Order;

import com.example.orderingsystem.Inventory.Packaging;

/**
 * Represents a packaging item chosen by the cashier for a specific CartItem,
 * along with how many units of that packaging are needed.
 */
public class SelectedPackaging {

    private final Packaging packaging;
    private double quantity;

    public SelectedPackaging(Packaging packaging, double quantity) {
        this.packaging = packaging;
        this.quantity  = quantity;
    }

    public Packaging getPackaging() { return packaging; }

    public double getQuantity()           { return quantity; }
    public void   setQuantity(double qty) { this.quantity = qty; }

    public int    getId()   { return packaging.getId(); }
    public String getName() { return packaging.getName(); }
    public String getUnit() { return packaging.getUnit(); }
}
