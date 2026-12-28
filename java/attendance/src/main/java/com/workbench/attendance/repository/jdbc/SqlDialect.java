package com.workbench.attendance.repository.jdbc;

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
            " FOR READ ONLY WITH UR"),
    /** H2 keeps the lock of FOR UPDATE until the transaction ends, and its plain reads never wait for a lock. */
    H2(" FOR UPDATE", "");

    private final String lockClause;
    private final String noWaitClause;

    SqlDialect(String lockClause, String noWaitClause) {
        this.lockClause = lockClause;
        this.noWaitClause = noWaitClause;
    }

    /** Locks the rows read until the transaction ends, even if they are not changed. */
    public String lockUntilCommit(String select) {
        return select + lockClause;
    }

    /**
     * Reads without waiting for a row that another job has locked, like an RPG file opened for input only.
     *
     * <p>On Db2 for i this is uncommitted read: it can see a change that the other job has not saved yet and may
     * still undo.
     */
    public String readWithoutWaiting(String select) {
        return select + noWaitClause;
    }
}
