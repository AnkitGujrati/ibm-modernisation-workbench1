package com.workbench.payroll.repository.jdbc;

/**
 * The places where the SQL depends on the database.
 *
 * <p>The DB2_FOR_I texts follow the Db2 for i syntax but have not been run on Db2 for i. The tests run H2.
 */
public enum SqlDialect {
    /**
     * Not run on Db2 for i. Each read names its isolation level, so the setting of the connection does not matter.
     */
    DB2_FOR_I(
            // Without the RS clause, cursor stability gives up the lock of an unchanged row when the cursor closes.
            " FOR UPDATE WITH RS USE AND KEEP EXCLUSIVE LOCKS",
            " FOR READ ONLY WITH UR",
            " FOR READ ONLY WITH CS",
            "RRN(PAYHIST)"),
    /** H2 keeps the lock of FOR UPDATE until the transaction ends, and its plain reads never wait for a lock. */
    H2(" FOR UPDATE", "", "", "_ROWID_");

    private final String lockClause;
    private final String noWaitClause;
    private final String committedClause;
    private final String payHistoryArrivalOrder;

    SqlDialect(String lockClause, String noWaitClause, String committedClause, String payHistoryArrivalOrder) {
        this.lockClause = lockClause;
        this.noWaitClause = noWaitClause;
        this.committedClause = committedClause;
        this.payHistoryArrivalOrder = payHistoryArrivalOrder;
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

    /** Reads only saved rows. On Db2 for i this can wait for a job that is adding or changing one. */
    public String readCommitted(String select) {
        return select + committedClause;
    }

    /**
     * An ORDER BY expression for the order in which the rows of PAYHIST were added. The table has no key, and
     * standard SQL has no word for that order.
     */
    public String payHistoryArrivalOrder() {
        return payHistoryArrivalOrder;
    }
}
