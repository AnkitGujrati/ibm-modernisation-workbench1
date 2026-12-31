package com.workbench.attsnd.model;

/** Checks values against the field sizes of the tables, and refuses those that do not fit. */
final class FieldLimits {
    private FieldLimits() {
    }

    /** Returns the whole number, or fails if it is negative or has more digits than the field. */
    static long number(long value, int digits, String field) {
        if (value < 0 || String.valueOf(value).length() > digits) {
            throw new IllegalArgumentException(
                    field + " holds 0 or a positive number of " + digits + " digits, not " + value);
        }
        return value;
    }

    static int number(int value, int digits, String field) {
        return (int) number((long) value, digits, field);
    }

    /**
     * Returns the text without blanks at the end, which have no meaning in a fixed-length field. Blanks in front and
     * other white space, such as a tab, do have a meaning and stay.
     */
    static String text(String value, int length, String field) {
        int end = value.length();
        while (end > 0 && value.charAt(end - 1) == ' ') {
            end--;
        }
        if (end > length) {
            throw new IllegalArgumentException(field + " has " + length + " characters and cannot hold " + end);
        }
        return value.substring(0, end);
    }
}
