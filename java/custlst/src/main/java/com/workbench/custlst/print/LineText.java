package com.workbench.custlst.print;

/** The text of one line, filled from left to right. The first column is 1, as in the DDS. */
class LineText {
    private final StringBuilder text = new StringBuilder();

    LineText put(int column, String value) {
        if (text.length() >= column) {
            throw new IllegalArgumentException("Column " + column + " is already used in '" + text + "'");
        }
        text.append(" ".repeat(column - 1 - text.length())).append(value);
        return this;
    }

    /** Without blanks at the end. */
    @Override
    public String toString() {
        return text.toString().stripTrailing();
    }
}
