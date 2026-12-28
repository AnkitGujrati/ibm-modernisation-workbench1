package com.workbench.payroll.model;

/**
 * A value does not fit the size of its field, and is refused.
 *
 * <p>Thrown for values that a caller or a file passes in, and for overtime pay, where the RPG stops with an error
 * too. It is not thrown for gross pay and the register totals: there the RPG loses the high digits without an
 * error, and so does {@link FixedFormatResult}.
 */
public class FieldOverflowException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public FieldOverflowException(String message) {
        super(message);
    }
}
