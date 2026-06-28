package com.example.orderingsystem.Inventory;

/**
 * Thrown by InventoryDAO, PackagingDAO, and CookwareDAO when an add or
 * rename-via-edit would create a duplicate name (case-insensitive) within
 * the same table.
 */
public class DuplicateNameException extends Exception {
    public DuplicateNameException(String message) {
        super(message);
    }
}
