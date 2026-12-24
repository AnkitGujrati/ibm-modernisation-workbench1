package com.workbench.payroll.model;

/** A row of GLACCT. */
public record LedgerAccount(int number, String name, String status) {
    private static final String OPEN = "A";

    public LedgerAccount {
        number = FieldLimits.number(number, 6, "GAACCT");
        name = FieldLimits.text(name, 30, "GANAME");
        status = FieldLimits.text(status, 1, "GASTAT");
    }

    public boolean isOpen() {
        return status.equals(OPEN);
    }
}
