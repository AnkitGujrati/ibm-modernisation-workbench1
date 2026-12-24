package com.workbench.payroll.repository.jdbc;

/**
 * How a database names the position of a row in PAYHIST. The table has no key and standard SQL has no word for the
 * order in which rows were added, so this is the one place where the SQL depends on the database.
 */
public enum ArrivalOrder {
    DB2_FOR_I("RRN(PAYHIST)"),
    H2("_ROWID_");

    private final String expression;

    ArrivalOrder(String expression) {
        this.expression = expression;
    }

    String expression() {
        return expression;
    }
}
