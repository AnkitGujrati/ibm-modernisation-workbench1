package com.workbench.payroll.service;

import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.PayRecord;
import java.math.BigDecimal;

/** Gross, tax and net pay of a week. */
public record PayRegisterTotals(BigDecimal gross, BigDecimal tax, BigDecimal net) {
    static final PayRegisterTotals ZERO =
            new PayRegisterTotals(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public PayRegisterTotals {
        gross = FieldLimits.decimal(gross, 11, 2, "TOTGRS");
        tax = FieldLimits.decimal(tax, 11, 2, "TOTTAX");
        net = FieldLimits.decimal(net, 11, 2, "TOTNET");
    }

    PayRegisterTotals plus(PayRecord record) {
        return new PayRegisterTotals(gross.add(record.gross()), tax.add(record.tax()), net.add(record.net()));
    }
}
