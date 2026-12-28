package com.workbench.attendance.repository.jdbc;

import com.workbench.attendance.repository.RepositoryException;
import com.workbench.attendance.repository.UnitOfWork;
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
            return runAndCommit(work, autoCommit);
        } catch (SQLException e) {
            throw new RepositoryException("The database transaction failed", e);
        } finally {
            active = false;
        }
    }

    private <T> T runAndCommit(Supplier<T> work, boolean autoCommit) throws SQLException {
        T result;
        try {
            result = work.get();
            connection.commit();
        } catch (SQLException | RuntimeException | Error failure) {
            undo(failure);
            // Only after a successful rollback: switching auto-commit on would commit what is still open.
            restoreAutoCommit(autoCommit);
            throw failure;
        }
        restoreAutoCommit(autoCommit);
        return result;
    }

    /** Fails if the changes cannot be undone, so that nobody is told that nothing was saved when that is not sure. */
    private void undo(Throwable failure) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            RepositoryException notUndone =
                    new RepositoryException("The database transaction could not be undone", rollbackFailure);
            notUndone.addSuppressed(failure);
            throw notUndone;
        }
    }

    /** The work is already saved or undone, so a failure here is logged and does not change what the user is told. */
    private void restoreAutoCommit(boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "The transaction has ended, but auto-commit could not be restored", e);
        }
    }
}
