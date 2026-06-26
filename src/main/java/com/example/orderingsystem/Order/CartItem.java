package com.example.orderingsystem.Order;

import com.example.orderingsystem.AddFood.MenuItem;
import javafx.beans.property.*;

import java.util.ArrayList;
import java.util.List;

public class CartItem {

    private final MenuItem menuItem;
    private final IntegerProperty quantity = new SimpleIntegerProperty(1);
    private final DoubleProperty subtotal  = new SimpleDoubleProperty();

    /** Packaging items the cashier selected for this cart entry. */
    private final List<SelectedPackaging> selectedPackaging = new ArrayList<>();

    public CartItem(MenuItem menuItem) {
        this.menuItem = menuItem;
        subtotal.bind(quantity.multiply(menuItem.getSellingPrice()));
    }

    public MenuItem getMenuItem() { return menuItem; }

    public int getQuantity()                    { return quantity.get(); }
    public IntegerProperty quantityProperty()   { return quantity; }
    public void setQuantity(int q)              { quantity.set(q); }

    public double getSubtotal()                 { return subtotal.get(); }
    public DoubleProperty subtotalProperty()    { return subtotal; }

    public String getName()  { return menuItem.getName(); }
    public double getPrice() { return menuItem.getSellingPrice(); }
    public int    getId()    { return menuItem.getId(); }

    // ── Packaging ─────────────────────────────────────────────────────────────

    public List<SelectedPackaging> getSelectedPackaging() {
        return selectedPackaging;
    }

    public void setSelectedPackaging(List<SelectedPackaging> items) {
        selectedPackaging.clear();
        if (items != null) selectedPackaging.addAll(items);
    }

    public boolean hasPackaging() {
        return !selectedPackaging.isEmpty();
    }
}
