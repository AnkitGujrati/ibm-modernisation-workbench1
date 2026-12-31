package com.workbench.custlst.print;

import java.math.BigDecimal;
import java.util.Locale;

/** The DDS edit codes of the report. */
final class EditCodes {
    private EditCodes() {
    }

    /** Edit code Z: no leading zeros and no sign, so zero is blank and -5 looks like 5. */
    static String z(int number, int width) {
        return right(number == 0 ? "" : String.valueOf(Math.abs(number)), width);
    }

    /**
     * Edit code J for an amount with two decimals: thousands separators, no zero before the decimal point, and a last
     * position for the minus sign.
     */
    static String j(BigDecimal amount, int width) {
        String digits = String.format(Locale.ROOT, "%,.2f", amount.abs());
        if (digits.startsWith("0.")) {
            digits = digits.substring(1);
        }
        return right(digits + (amount.signum() < 0 ? "-" : " "), width);
    }

    /** Edit code Y for a date that already has its slashes: a zero in the first position is blank. */
    static String y(String date) {
        return date.startsWith("0") ? " " + date.substring(1) : date;
    }

    private static String right(String text, int width) {
        return " ".repeat(width - text.length()) + text;
    }
}
