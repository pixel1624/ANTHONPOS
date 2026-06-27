package com.example.orderingsystem.Inventory;

import javafx.beans.property.*;

public class Ingredient {

    private final IntegerProperty id;
    private final StringProperty  name;
    private final DoubleProperty  quantity;
    private final StringProperty  unit;
    private final DoubleProperty  price;
    /**
     * The denominator for the price ratio.
     * e.g. price=150, priceQuantity=500 means ₱150 per 500 g/ml/pcs.
     * Defaults to 1.0 (meaning price is per 1 base unit).
     */
    private final DoubleProperty  priceQuantity;
    private final DoubleProperty  lowStockThreshold;
    private final StringProperty  category;

    public Ingredient(int id, String name, double quantity, String unit,
                      double price, double priceQuantity,
                      double lowStockThreshold, String category) {
        this.id                = new SimpleIntegerProperty(id);
        this.name              = new SimpleStringProperty(name);
        this.quantity          = new SimpleDoubleProperty(quantity);
        this.unit              = new SimpleStringProperty(unit);
        this.price             = new SimpleDoubleProperty(price);
        this.priceQuantity     = new SimpleDoubleProperty(priceQuantity <= 0 ? 1.0 : priceQuantity);
        this.lowStockThreshold = new SimpleDoubleProperty(lowStockThreshold);
        this.category          = new SimpleStringProperty(category != null ? category : "");
    }

    /** Legacy constructor — priceQuantity defaults to 1.0, category defaults to empty. */
    public Ingredient(int id, String name, double quantity, String unit,
                      double price, double lowStockThreshold, String category) {
        this(id, name, quantity, unit, price, 1.0, lowStockThreshold, category);
    }

    /** Legacy constructor — priceQuantity and category default. */
    public Ingredient(int id, String name, double quantity, String unit,
                      double price, double lowStockThreshold) {
        this(id, name, quantity, unit, price, 1.0, lowStockThreshold, "");
    }

    public int    getId()                           { return id.get(); }
    public IntegerProperty idProperty()             { return id; }

    public String getName()                         { return name.get(); }
    public void   setName(String v)                 { name.set(v); }
    public StringProperty nameProperty()            { return name; }

    public double getQuantity()                     { return quantity.get(); }
    public void   setQuantity(double v)             { quantity.set(v); }
    public DoubleProperty quantityProperty()        { return quantity; }

    public String getUnit()                         { return unit.get(); }
    public void   setUnit(String v)                 { unit.set(v); }
    public StringProperty unitProperty()            { return unit; }

    public double getPrice()                        { return price.get(); }
    public void   setPrice(double v)                { price.set(v); }
    public DoubleProperty priceProperty()           { return price; }

    public double getPriceQuantity()                { return priceQuantity.get(); }
    public void   setPriceQuantity(double v)        { priceQuantity.set(v <= 0 ? 1.0 : v); }
    public DoubleProperty priceQuantityProperty()   { return priceQuantity; }

    /**
     * Convenience: cost per single base unit.
     * e.g. ₱150 per 500g → 0.30 ₱/g
     */
    public double getPricePerUnit() {
        double pq = priceQuantity.get();
        return (pq > 0) ? (price.get() / pq) : price.get();
    }

    public double getLowStockThreshold()                  { return lowStockThreshold.get(); }
    public void   setLowStockThreshold(double v)          { lowStockThreshold.set(v); }
    public DoubleProperty lowStockThresholdProperty()     { return lowStockThreshold; }

    public String getCategory()                     { return category.get(); }
    public void   setCategory(String v)             { category.set(v != null ? v : ""); }
    public StringProperty categoryProperty()        { return category; }

    public boolean isLowStock() {
        return quantity.get() <= lowStockThreshold.get();
    }
}