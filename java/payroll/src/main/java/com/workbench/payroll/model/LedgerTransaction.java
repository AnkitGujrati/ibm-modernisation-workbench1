package com.workbench.payroll.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A row of GLTRAN. A debit is positive, a credit negative. */
public record LedgerTransaction(int account, LocalDate postingDate, BigDecimal amount, String source, int reference) {
    public LedgerTransaction {
        account = FieldLimits.number(account, 6, "GTACCT");
        amount = FieldLimits.decimal(amount, 11, 2, "GTAMT");
        source = FieldLimits.text(source, 3, "GTSRC");
        reference = FieldLimits.number(reference, 7, "GTREF");
    }
}
