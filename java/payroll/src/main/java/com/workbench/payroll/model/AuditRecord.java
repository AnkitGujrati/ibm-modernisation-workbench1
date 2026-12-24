package com.workbench.payroll.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A row of AUDITLOG. */
public record AuditRecord(
        int recordKey, BigDecimal oldValue, BigDecimal newValue, LocalDate date, String action, String user) {
    public AuditRecord {
        recordKey = FieldLimits.number(recordKey, 7, "ALCUST");
        oldValue = FieldLimits.decimal(oldValue, 11, 2, "ALOLD");
        newValue = FieldLimits.decimal(newValue, 11, 2, "ALNEW");
        action = FieldLimits.text(action, 10, "ALACTN");
        user = FieldLimits.text(user, 10, "ALUSER");
    }
}
