package com.workbench.attendance.model;

/** A value that a caller or a file passes in does not fit the size of its field, and is refused. */
public class FieldOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FieldOverflowException(String message) {
        super(message);
    }
}
