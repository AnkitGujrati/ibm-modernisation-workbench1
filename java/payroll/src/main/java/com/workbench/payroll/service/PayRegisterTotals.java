package com.workbench.payroll.service;

import com.workbench.payroll.model.FieldLimits;
import com.workbench.payroll.model.FixedFormatResult;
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

    /**
     * PAYREG-R04: adds one pay record. A total of 1,000,000,000.00 or more LOSES ITS HIGH DIGITS, without an error.
     * Each total loses them on its own, so gross can then differ from tax plus net.
     */
    PayRegisterTotals plusLosingHighDigits(PayRecord payRecord) {
        return new PayRegisterTotals(
                addLosingHighDigits(gross, payRecord.gross()),
                addLosingHighDigits(tax, payRecord.tax()),
                addLosingHighDigits(net, payRecord.net()));
    }

    private static BigDecimal addLosingHighDigits(BigDecimal total, BigDecimal amount) {
        return FixedFormatResult.roundAndLoseHighDigits(total.add(amount), 11, 2);
    }
}
