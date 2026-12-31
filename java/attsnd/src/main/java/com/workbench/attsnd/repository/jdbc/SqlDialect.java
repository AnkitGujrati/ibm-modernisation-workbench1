package com.workbench.attsnd.repository.jdbc;

import java.sql.SQLException;

/**
 * The places where the SQL depends on the database.
 *
 * <p>The DB2_FOR_I texts follow the Db2 for i syntax but have not been run on Db2 for i. The tests run H2.
 */
public enum SqlDialect {
    /** Each read names its isolation level, so the setting of the connection does not matter. */
    DB2_FOR_I(
            // Without the RS clause, cursor stability gives up the lock of an unchanged row when the cursor closes.
            " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS",
            " FOR READ ONLY WITH CS",
            // SQL0913, given after the record wait time of the table, 60 seconds by default.
            "57033"),
    /** H2 keeps the lock of FOR UPDATE until the transaction ends, and reads only committed rows by default. */
    H2(" FOR UPDATE", "", "HYT00");

    private final String lockClause;
    private final String committedClause;
    private final String rowInUseState;

    SqlDialect(String lockClause, String committedClause, String rowInUseState) {
        this.lockClause = lockClause;
        this.committedClause = committedClause;
        this.rowInUseState = rowInUseState;
    }

    /** Locks the rows read until the transaction ends, even if they are not changed. */
    public String lockUntilCommit(String select) {
        return select + lockClause;
    }

    /**
     * Reads only what other jobs have committed.
     *
     * <p>On Db2 for i this can wait for a row that another job is changing. The RPG does not wait, but could read a
     * change that is undone afterwards.
     */
    public String readCommitted(String select) {
        return select + committedClause;
    }

    /** Whether the statement failed because another job kept the row locked for too long. */
    boolean isRowInUse(SQLException e) {
        return rowInUseState.equals(e.getSQLState());
    }
}
