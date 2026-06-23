package com.example.orderingsystem.Inventory;

/**
 * UnitConverter — single source of truth for unit formatting and conversion.
 *
 * RULES:
 *   • The database always stores quantities in BASE units: g, ml, pcs (or any count unit).
 *   • kg and L are display-only aliases — shown in the table but never stored.
 *   • All arithmetic (deduction, thresholds, recipe amounts) uses base values directly.
 *   • Non-base units entered anywhere (kg, oz, tsp, cup…) are converted to base on save.
 *
 * BASE UNIT definitions:
 *   Weight base : g   (kg, oz, lb, tsp-dry, tbsp-dry, cup-dry convert to g)
 *   Volume base : ml  (L, tsp-wet, tbsp-wet, cup-wet convert to ml)
 *   Count base  : pcs (slice, pack, sachet, bottle, can, bunch, loaf, sheet → 1:1)
 */
public final class UnitConverter {

    private UnitConverter() {}

    // ── Display formatting ────────────────────────────────────────────────────

    /**
     * Formats a base-unit quantity into a human-readable string.
     * e.g. format(2500, "g") → "2.5 kg"
     *      format(500,  "g") → "500 g"
     *      format(1000, "ml") → "1 L"
     */
    public static String format(double quantity, String baseUnit) {
        if (baseUnit == null) return formatNum(quantity);
        return switch (baseUnit.trim().toLowerCase()) {
            case "g"   -> quantity >= 1000
                            ? formatNum(quantity / 1000.0) + " kg"
                            : formatNum(quantity) + " g";
            case "ml"  -> quantity >= 1000
                            ? formatNum(quantity / 1000.0) + " L"
                            : formatNum(quantity) + " ml";
            case "pcs" -> formatNum(quantity) + " pcs";
            default    -> formatNum(quantity) + " " + baseUnit;
        };
    }

    /** Convenience: "500 g (min: 200 g)" style string. */
    public static String formatWithThreshold(double quantity, double threshold, String baseUnit) {
        return format(quantity, baseUnit) + " (min: " + format(threshold, baseUnit) + ")";
    }

    // ── Split-column display (Quantity column shows number, Unit column shows label) ──

    /**
     * Returns the numeric value scaled for display only — no unit suffix.
     * Use this for the Quantity table column when Unit column shows the label separately.
     *
     * toDisplayValue(2500, "g")  → 2.5   (Unit col shows "kg")
     * toDisplayValue(500,  "g")  → 500   (Unit col shows "g")
     * toDisplayValue(1500, "ml") → 1.5   (Unit col shows "L")
     */
    public static double toDisplayValue(double quantity, String baseUnit) {
        if (baseUnit == null) return quantity;
        return switch (baseUnit.trim().toLowerCase()) {
            case "g", "ml" -> quantity >= 1000 ? quantity / 1000.0 : quantity;
            default        -> quantity;
        };
    }

    /**
     * Returns the unit label to show in the Unit table column,
     * upgrading to the larger unit when quantity warrants it.
     *
     * displayUnit(2500, "g")  → "kg"
     * displayUnit(500,  "g")  → "g"
     * displayUnit(1500, "ml") → "L"
     */
    public static String displayUnit(double quantity, String baseUnit) {
        if (baseUnit == null) return "";
        return switch (baseUnit.trim().toLowerCase()) {
            case "g"  -> quantity >= 1000 ? "kg" : "g";
            case "ml" -> quantity >= 1000 ? "L"  : "ml";
            default   -> baseUnit.trim();
        };
    }

    // ── Simple base conversion (inventory dialog — single unit entry) ─────────

    /**
     * Converts a value in a display unit to the DB base unit.
     * Used when the inventory dialog accepts kg/L directly.
     *
     * toBase(2,   "kg") → 2000.0
     * toBase(1.5, "L")  → 1500.0
     * toBase(500, "g")  → 500.0  (no-op)
     */
    public static double toBase(double value, String displayUnit) {
        if (displayUnit == null) return value;
        return switch (displayUnit.trim()) {
            case "kg" -> value * 1000.0;
            case "L"  -> value * 1000.0;
            default   -> value;
        };
    }

    /**
     * Maps a display unit to its canonical DB base unit string.
     * toBaseUnit("kg") → "g"
     * toBaseUnit("L")  → "ml"
     * toBaseUnit("g")  → "g"
     */
    public static String toBaseUnit(String displayUnit) {
        if (displayUnit == null) return "";
        return switch (displayUnit.trim()) {
            case "kg" -> "g";
            case "L"  -> "ml";
            default   -> displayUnit.trim();
        };
    }

    // ── Full multi-unit conversion (menu → inventory base) ───────────────────

    /**
     * Converts a quantity entered in any unit to the inventory's base unit,
     * ready to write to menu_ingredients.quantity_required.
     *
     * The inventoryBaseUnit determines which physical dimension to target:
     *   "g"  → weight target (kg, oz, lb convert to g; tsp/tbsp/cup use dry factors)
     *   "ml" → volume target (L converts to ml; tsp/tbsp/cup use volume factors)
     *   other → count-based (1:1 pass-through)
     *
     * Examples:
     *   toInventoryBase(2,   "kg",  "g")  → 2000.0
     *   toInventoryBase(1.5, "L",   "ml") → 1500.0
     *   toInventoryBase(3,   "tsp", "ml") → 14.787  (3 × 4.929 ml)
     *   toInventoryBase(3,   "tsp", "g")  → 12.0    (3 × 4 g dry)
     *   toInventoryBase(5,   "g",   "g")  → 5.0     (no-op)
     */
    public static double toInventoryBase(double value, String displayUnit, String inventoryBaseUnit) {
        if (displayUnit == null || inventoryBaseUnit == null) return value;
        String du  = displayUnit.trim().toLowerCase();
        String ibu = inventoryBaseUnit.trim().toLowerCase();

        return switch (du) {
            // Already base — pass through regardless of target
            case "g"   -> value;
            case "ml"  -> value;

            // Weight conversions (always to g)
            case "kg"  -> value * 1000.0;
            case "oz"  -> value * 28.3495;
            case "lb"  -> value * 453.592;

            // Volume conversions (always to ml)
            case "l"   -> value * 1000.0;

            // Ambiguous units — use inventory base to pick the right factor
            case "tsp"  -> ibu.equals("ml") ? value * 4.92892  : value * 4.0;
            case "tbsp" -> ibu.equals("ml") ? value * 14.7868  : value * 12.0;
            case "cup"  -> ibu.equals("ml") ? value * 236.588  : value * 128.0;

            // Count-based — always 1:1
            default -> value;
        };
    }

    /**
     * Returns true if displayUnit is physically compatible with inventoryBaseUnit
     * (i.e. the conversion makes sense without mixing weight and volume).
     *
     * isCompatible("kg",  "g")   → true   (both weight)
     * isCompatible("L",   "ml")  → true   (both volume)
     * isCompatible("tsp", "g")   → true   (ambiguous — acceptable dry weight)
     * isCompatible("kg",  "ml")  → false  (weight vs volume)
     * isCompatible("oz",  "pcs") → false  (weight vs count)
     */
    public static boolean isCompatible(String displayUnit, String inventoryBaseUnit) {
        if (displayUnit == null || inventoryBaseUnit == null) return true;
        String du  = displayUnit.trim().toLowerCase();
        String ibu = inventoryBaseUnit.trim().toLowerCase();

        boolean duIsWeight  = switch (du) { case "g","kg","oz","lb" -> true; default -> false; };
        boolean duIsVolume  = switch (du) { case "ml","l"           -> true; default -> false; };
        boolean duIsAmbig   = switch (du) { case "tsp","tbsp","cup" -> true; default -> false; };

        return switch (ibu) {
            case "g"  -> duIsWeight || duIsAmbig || du.equals("g");
            case "ml" -> duIsVolume || duIsAmbig || du.equals("ml");
            default   -> !duIsWeight && !duIsVolume; // count-based inventory accepts count units
        };
    }

    /** Returns true if the unit is a stored base unit (g, ml, or any count unit). */
    public static boolean isBaseUnit(String unit) {
        if (unit == null) return false;
        return switch (unit.trim().toLowerCase()) {
            case "g", "ml", "pcs", "slice", "pack", "sachet",
                 "bottle", "can", "bunch", "loaf", "sheet" -> true;
            default -> false;
        };
    }

    // ── Numeric formatting ────────────────────────────────────────────────────

    /**
     * Formats a double cleanly:
     *   whole numbers  → "2", "1000"  (no trailing .0)
     *   decimals       → "2.5", "0.125"  (up to 3 places, no trailing zeros)
     */
    public static String formatNum(double v) {
        if (v == Math.floor(v) && !Double.isInfinite(v)) {
            return String.valueOf((long) v);
        }
        String s = String.format("%.3f", v);
        s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s;
    }
}
