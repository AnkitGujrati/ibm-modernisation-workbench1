package com.workbench.attendance.model;

/** A value does not fit the size of its field, and is refused. */
public class FieldOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FieldOverflowException(String message) {
        super(message);
    }
}
