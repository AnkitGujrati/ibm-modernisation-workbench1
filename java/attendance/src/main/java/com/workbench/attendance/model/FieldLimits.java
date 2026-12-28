package com.workbench.attendance.model;

import java.math.BigDecimal;

/** Checks values against the field sizes of the DDS, and refuses those that do not fit. */
public final class FieldLimits {
    private FieldLimits() {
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
