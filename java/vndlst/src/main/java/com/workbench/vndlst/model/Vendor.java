package com.workbench.vndlst.model;

import java.math.BigDecimal;

/**
 * A row of VENDMAST.
 *
 * @param status A is active, H is on hold; other values are not refused
 * @param balance the amount owed to the vendor, negative if the vendor owes us
 */
public record Vendor(int number, String name, String status, BigDecimal balance) {
    private static final String ACTIVE = "A";

    public Vendor {
        number = FieldLimits.number(number, 5, "VMVEND");
        name = FieldLimits.text(name, 30, "VMNAME");
        status = FieldLimits.text(status, 1, "VMSTAT");
        balance = FieldLimits.amount(balance, 11, 2, "VMBAL");
    }

    public boolean isActive() {
        return status.equals(ACTIVE);
    }
}
