package com.workbench.payroll.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Checks values against the field sizes of the DDS, so that a wrong amount is never stored. */
public final class FieldLimits {
    private FieldLimits() {
    }

    /** Returns the amount with exactly the scale of the field, or fails if digits would be lost at either end. */
    public static BigDecimal decimal(BigDecimal value, int digits, int scale, String field) {
        if (value.stripTrailingZeros().scale() > scale) {
            throw new FieldOverflowException(field + " has " + scale + " decimals and cannot hold " + value);
        }
        BigDecimal scaled = value.setScale(scale, RoundingMode.UNNECESSARY);
        if (scaled.precision() > digits) {
            throw new FieldOverflowException(
                    field + " has " + digits + " digits, " + scale + " of them decimals, and cannot hold " + value);
        }
        return scaled;
    }

    /** Returns the whole number, or fails if it has more digits than the field. */
    public static int number(int value, int digits, String field) {
        if (BigDecimal.valueOf(value).precision() > digits) {
            throw new FieldOverflowException(field + " has " + digits + " digits and cannot hold " + value);
        }
        return value;
    }

    /** Returns the text without trailing blanks, which have no meaning in a fixed-length field. */
    public static String text(String value, int length, String field) {
        String stripped = value.stripTrailing();
        if (stripped.length() > length) {
            throw new FieldOverflowException(
                    field + " has " + length + " characters and cannot hold '" + stripped + "'");
        }
        return stripped;
    }
}
