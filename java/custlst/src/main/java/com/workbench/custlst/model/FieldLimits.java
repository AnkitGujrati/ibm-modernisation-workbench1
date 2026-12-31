package com.workbench.custlst.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Checks values against the field sizes of the DDS, and refuses those that do not fit. */
public final class FieldLimits {
    private FieldLimits() {
    }

    /** Returns the whole number, or fails if it has more digits than the field. */
    public static int number(int value, int digits, String field) {
        if (String.valueOf(Math.abs((long) value)).length() > digits) {
            throw new IllegalArgumentException(field + " has " + digits + " digits and cannot hold " + value);
        }
        return value;
    }

    /** Returns the amount with the decimals of the field, or fails if it has more digits or decimals. */
    public static BigDecimal amount(BigDecimal value, int digits, int decimals, String field) {
        if (value.stripTrailingZeros().scale() > decimals
                || value.setScale(decimals, RoundingMode.UNNECESSARY).precision() > digits) {
            throw new IllegalArgumentException(field + " has " + digits + " digits, " + decimals
                    + " of them decimals, and cannot hold " + value.toPlainString());
        }
        return value.setScale(decimals, RoundingMode.UNNECESSARY);
    }

    /**
     * Returns the text without trailing blanks, which have no meaning in a fixed-length field. Other white space, such
     * as a tab, does have a meaning and stays.
     */
    public static String text(String value, int length, String field) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == ' ') {
            end--;
        }
        String stripped = value.substring(0, end);
        if (stripped.length() > length) {
            throw new IllegalArgumentException(
                    field + " has " + length + " characters and cannot hold '" + stripped + "'");
        }
        return stripped;
    }
}
