package com.workbench.attendance.repository;

/** Someone else has locked the row, or has added a row with the same key. Trying again later can succeed. */
public class RowInUseException extends RepositoryException {
    private static final long serialVersionUID = 1L;

    public RowInUseException(String message) {
        super(message);
    }

    public RowInUseException(String message, Throwable cause) {
        super(message, cause);
    }
}
