package com.workbench.payroll.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Tax on the gross pay of one week. Always fits its field: at most 3999740.00 on the largest gross. */
final class WeeklyTax {
    private static final BigDecimal FREE_UP_TO = new BigDecimal("300");
    private static final BigDecimal BASIC_UP_TO = new BigDecimal("1000");
    private static final BigDecimal BASIC_RATE = new BigDecimal("0.20");
    private static final BigDecimal HIGHER_RATE = new BigDecimal("0.40");
    private static final BigDecimal TAX_ON_FULL_BASIC_BAND = new BigDecimal("140");

    private WeeklyTax() {
    }

    static BigDecimal on(BigDecimal gross) {
        // PAYCALC-R07: nothing up to and including 300, also for negative pay.
        if (gross.compareTo(FREE_UP_TO) <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        // PAYCALC-R08: 20 percent of the part above 300, up to and including 1000.
        if (gross.compareTo(BASIC_UP_TO) <= 0) {
            return round(gross.subtract(FREE_UP_TO).multiply(BASIC_RATE));
        }
        // PAYCALC-R09: 140 plus 40 percent of the part above 1000.
        return round(TAX_ON_FULL_BASIC_BAND.add(gross.subtract(BASIC_UP_TO).multiply(HIGHER_RATE)));
    }

    private static BigDecimal round(BigDecimal exact) {
        return exact.setScale(2, RoundingMode.HALF_UP);
    }
}
