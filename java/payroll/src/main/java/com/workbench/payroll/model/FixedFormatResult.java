package com.workbench.payroll.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Stores a result the way fixed-format RPG operations (ADD, MULT, DIV) do: digits that do not fit are lost.
 *
 * <p>This is not a check. It keeps approved behaviour that can give a wrong amount without any error. New code
 * should use {@link FieldLimits}, which refuses such a value.
 */
public final class FixedFormatResult {
    private FixedFormatResult() {
    }

    /**
     * Rounds half up, away from zero, to the decimals of the field and then silently drops the high digits that do
     * not fit. The sign stays. For example 10000000.25 becomes 0.25 in a field of 9 digits, 2 of them decimals.
     */
    public static BigDecimal roundAndLoseHighDigits(BigDecimal exact, int digits, int scale) {
        BigDecimal firstLostUnit = BigDecimal.TEN.pow(digits - scale);
        return exact.setScale(scale, RoundingMode.HALF_UP).remainder(firstLostUnit);
    }
}
