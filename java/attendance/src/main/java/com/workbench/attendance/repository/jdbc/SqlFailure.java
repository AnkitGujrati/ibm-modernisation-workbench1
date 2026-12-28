package com.workbench.attendance.repository.jdbc;

import com.workbench.attendance.repository.RepositoryException;
import com.workbench.attendance.repository.RowInUseException;
import java.sql.SQLException;
import java.util.Set;

/** Tells a row that someone else is using apart from every other database error. */
final class SqlFailure {
    /** The Db2 for i codes come from its manual and have not been seen on Db2 for i. */
    private static final Set<String> ROW_IN_USE = Set.of(
            "23505", // duplicate key, on both databases
            "57033", // Db2 for i: row or object in use, or deadlock
            "40001", // deadlock or lock timeout with rollback
            "HYT00"); // H2: lock timeout

    private SqlFailure() {
    }

    static RepositoryException toException(String message, SQLException cause) {
        return ROW_IN_USE.contains(String.valueOf(cause.getSQLState()))
                ? new RowInUseException(message, cause)
                : new RepositoryException(message, cause);
    }
}
