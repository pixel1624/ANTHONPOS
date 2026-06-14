package com.example.orderingsystem.Inventory;

import javafx.beans.property.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Cookware {

    // ── Status constants ──────────────────────────────────────────────────────
    public static final String STATUS_GOOD         = "Good";
    public static final String STATUS_NEEDS_REPAIR = "Needs Repair";
    public static final String STATUS_CONDEMNED    = "Condemned";

    // ── Properties ───────────────────────────────────────────────────────────
    private final IntegerProperty id;
    private final StringProperty  name;
    private final ObjectProperty<LocalDate> dateBought;
    private final StringProperty  batchNo;
    private final IntegerProperty depreciationMonths;
    private final DoubleProperty  purchaseCost;
    private final IntegerProperty quantity;
    private final StringProperty  condition;
    private final StringProperty  notes;
    private final StringProperty  category;   // ← NEW

    public Cookware(int id, String name, LocalDate dateBought, String batchNo,
                    int depreciationMonths, double purchaseCost, int quantity,
                    String condition, String notes, String category) {
        this.id                 = new SimpleIntegerProperty(id);
        this.name               = new SimpleStringProperty(name);
        this.dateBought         = new SimpleObjectProperty<>(dateBought);
        this.batchNo            = new SimpleStringProperty(batchNo);
        this.depreciationMonths = new SimpleIntegerProperty(depreciationMonths);
        this.purchaseCost       = new SimpleDoubleProperty(purchaseCost);
        this.quantity           = new SimpleIntegerProperty(quantity);
        this.condition          = new SimpleStringProperty(condition);
        this.notes              = new SimpleStringProperty(notes);
        this.category           = new SimpleStringProperty(category != null ? category : "");
    }

    /** Legacy constructor — category defaults to empty. */
    public Cookware(int id, String name, LocalDate dateBought, String batchNo,
                    int depreciationMonths, double purchaseCost, int quantity,
                    String condition, String notes) {
        this(id, name, dateBought, batchNo, depreciationMonths, purchaseCost,
             quantity, condition, notes, "");
    }

    // ── id ────────────────────────────────────────────────────────────────────
    public int getId()                      { return id.get(); }
    public IntegerProperty idProperty()     { return id; }

    // ── name ──────────────────────────────────────────────────────────────────
    public String getName()                 { return name.get(); }
    public void setName(String v)           { name.set(v); }
    public StringProperty nameProperty()    { return name; }

    // ── dateBought ────────────────────────────────────────────────────────────
    public LocalDate getDateBought()                        { return dateBought.get(); }
    public void setDateBought(LocalDate v)                  { dateBought.set(v); }
    public ObjectProperty<LocalDate> dateBoughtProperty()   { return dateBought; }

    // ── batchNo ───────────────────────────────────────────────────────────────
    public String getBatchNo()              { return batchNo.get(); }
    public void setBatchNo(String v)        { batchNo.set(v); }
    public StringProperty batchNoProperty() { return batchNo; }

    // ── depreciationMonths ────────────────────────────────────────────────────
    public int getDepreciationMonths()                      { return depreciationMonths.get(); }
    public void setDepreciationMonths(int v)                { depreciationMonths.set(v); }
    public IntegerProperty depreciationMonthsProperty()     { return depreciationMonths; }

    // ── purchaseCost ──────────────────────────────────────────────────────────
    public double getPurchaseCost()                     { return purchaseCost.get(); }
    public void setPurchaseCost(double v)               { purchaseCost.set(v); }
    public DoubleProperty purchaseCostProperty()        { return purchaseCost; }

    // ── quantity ──────────────────────────────────────────────────────────────
    public int getQuantity()                            { return quantity.get(); }
    public void setQuantity(int v)                      { quantity.set(v); }
    public IntegerProperty quantityProperty()           { return quantity; }

    // ── condition ─────────────────────────────────────────────────────────────
    public String getCondition()                        { return condition.get(); }
    public void setCondition(String v)                  { condition.set(v); }
    public StringProperty conditionProperty()           { return condition; }

    // ── notes ─────────────────────────────────────────────────────────────────
    public String getNotes()                            { return notes.get(); }
    public void setNotes(String v)                      { notes.set(v); }
    public StringProperty notesProperty()               { return notes; }

    // ── category ──────────────────────────────────────────────────────────────
    public String getCategory()                         { return category.get(); }
    public void setCategory(String v)                   { category.set(v != null ? v : ""); }
    public StringProperty categoryProperty()            { return category; }

    // ── Derived fields ────────────────────────────────────────────────────────

    public LocalDate getDepreciationDate() {
        if (dateBought.get() == null) return null;
        return dateBought.get().plusMonths(depreciationMonths.get());
    }

    public double getCurrentValue() {
        LocalDate deprDate = getDepreciationDate();
        if (deprDate == null || depreciationMonths.get() <= 0) return 0;
        LocalDate today = LocalDate.now();
        if (!today.isBefore(deprDate)) return 0;
        long monthsElapsed = ChronoUnit.MONTHS.between(dateBought.get(), today);
        monthsElapsed = Math.max(0, Math.min(monthsElapsed, depreciationMonths.get()));
        double monthly = purchaseCost.get() / depreciationMonths.get();
        return purchaseCost.get() - (monthly * monthsElapsed);
    }

    public String getDepreciationStatus() {
        LocalDate deprDate = getDepreciationDate();
        if (deprDate == null) return "OK";
        LocalDate today = LocalDate.now();
        long daysLeft = ChronoUnit.DAYS.between(today, deprDate);
        if (daysLeft < 0)   return "OVERDUE";
        if (daysLeft <= 30) return "DUE SOON";
        return "OK";
    }

    public long getDaysUntilDepreciation() {
        LocalDate deprDate = getDepreciationDate();
        if (deprDate == null) return Long.MAX_VALUE;
        return ChronoUnit.DAYS.between(LocalDate.now(), deprDate);
    }
}
