package com.example.orderingsystem.Inventory;

import javafx.beans.property.*;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

public class Cookware {

    // ── Status constants ──────────────────────────────────────────────────────
    public static final String STATUS_GOOD        = "Good";
    public static final String STATUS_NEEDS_REPAIR = "Needs Repair";
    public static final String STATUS_CONDEMNED    = "Condemned";

    // ── Properties ───────────────────────────────────────────────────────────
    private final IntegerProperty id;
    private final StringProperty  name;
    private final ObjectProperty<LocalDate> dateBought;
    private final StringProperty  batchNo;
    private final IntegerProperty depreciationMonths;   // period in months
    private final DoubleProperty  purchaseCost;
    private final IntegerProperty quantity;
    private final StringProperty  condition;
    private final StringProperty  notes;

    // datePreciation is always derived — no separate property needed

    public Cookware(int id,
                    String name,
                    LocalDate dateBought,
                    String batchNo,
                    int depreciationMonths,
                    double purchaseCost,
                    int quantity,
                    String condition,
                    String notes) {
        this.id                 = new SimpleIntegerProperty(id);
        this.name               = new SimpleStringProperty(name);
        this.dateBought         = new SimpleObjectProperty<>(dateBought);
        this.batchNo            = new SimpleStringProperty(batchNo);
        this.depreciationMonths = new SimpleIntegerProperty(depreciationMonths);
        this.purchaseCost       = new SimpleDoubleProperty(purchaseCost);
        this.quantity           = new SimpleIntegerProperty(quantity);
        this.condition          = new SimpleStringProperty(condition);
        this.notes              = new SimpleStringProperty(notes);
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

    // ── Derived fields ────────────────────────────────────────────────────────

    /** Depreciation date = dateBought + depreciationMonths */
    public LocalDate getDepreciationDate() {
        if (dateBought.get() == null) return null;
        return dateBought.get().plusMonths(depreciationMonths.get());
    }

    /**
     * Current book value using straight-line depreciation.
     * Returns 0 if already past depreciation date.
     */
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

    /**
     * Depreciation status:
     *   "OVERDUE"   — past depreciation date
     *   "DUE SOON"  — within 30 days
     *   "OK"        — more than 30 days away
     */
    public String getDepreciationStatus() {
        LocalDate deprDate = getDepreciationDate();
        if (deprDate == null) return "OK";
        LocalDate today = LocalDate.now();
        long daysLeft = ChronoUnit.DAYS.between(today, deprDate);
        if (daysLeft < 0)  return "OVERDUE";
        if (daysLeft <= 30) return "DUE SOON";
        return "OK";
    }

    /** How many days remain until depreciation (negative = already overdue). */
    public long getDaysUntilDepreciation() {
        LocalDate deprDate = getDepreciationDate();
        if (deprDate == null) return Long.MAX_VALUE;
        return ChronoUnit.DAYS.between(LocalDate.now(), deprDate);
    }
}
