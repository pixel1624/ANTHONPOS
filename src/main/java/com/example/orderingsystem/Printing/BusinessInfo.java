package com.example.orderingsystem.Printing;

/** Fixed business details shown on every printed Receipt and Sales Invoice. */
public final class BusinessInfo {
    private BusinessInfo() {}

    public static final String NAME          = "Zeny's and Kids Cuisine";
    public static final String ADDRESS       = "376 Banana St. NAPICO Manggahan Pasig City";
    public static final String PHONE         = "(02) 7955 3994";
    public static final String WEBSITE       = "www.facebook.com/zenyscuisine";
    public static final String CONTACT_NAME  = "Anthon Ramos";
    public static final String CONTACT_PHONE = "(02) 955 3994";
    public static final String CONTACT_EMAIL = "Anthonr50@gmail.com";

    // ── Tax / BIR info ───────────────────────────────────────────────────────
    // Leave TIN blank ("") to hide the TIN line entirely.
    public static final String  TIN            = ""; // e.g. "123-456-789-000"
    public static final boolean VAT_REGISTERED = true; // false = "NON-VAT" label instead
}