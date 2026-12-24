package com.workbench.payroll.model;

/**
 * A value does not fit the size of its database field.
 *
 * <p>Deliberate difference from the RPG, which in some places drops the high digits without an error.
 */
public class FieldOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FieldOverflowException(String message) {
        super(message);
    }
}
