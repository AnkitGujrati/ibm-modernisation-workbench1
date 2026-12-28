package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.repository.RepositoryException;
import com.workbench.payroll.repository.UnitOfWork;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/** One database transaction. The repositories that take part must use the same connection. */
public class JdbcUnitOfWork implements UnitOfWork {
    private static final Logger LOG = System.getLogger(JdbcUnitOfWork.class.getName());

    private final Connection connection;
    private boolean active;

    public JdbcUnitOfWork(Connection connection) {
        this.connection = connection;
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        if (active) {
            throw new IllegalStateException("A unit of work is already running");
        }
        active = true;
        try {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            T result = runAndCommit(work, autoCommit);
            restoreAutoCommitAfterCommit(autoCommit);
            return result;
        } catch (SQLException e) {
            throw new RepositoryException("The database transaction failed", e);
        } finally {
            active = false;
        }
    }

    private <T> T runAndCommit(Supplier<T> work, boolean autoCommit) throws SQLException {
        try {
            T result = work.get();
            connection.commit();
            return result;
        } catch (SQLException | RuntimeException | Error failure) {
            try {
                connection.rollback();
                // Only after a successful rollback: switching auto-commit on would commit what is still open.
                connection.setAutoCommit(autoCommit);
            } catch (SQLException rollbackFailure) {
                failure.addSuppressed(rollbackFailure);
            }
            throw failure;
        }
    }

    /** The work is already saved, so a failure here is logged and not reported as a failed transaction. */
    private void restoreAutoCommitAfterCommit(boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "The transaction was committed, but auto-commit could not be restored", e);
        }
    }
}
