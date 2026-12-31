package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.repository.RepositoryException;
import com.workbench.attsnd.repository.UnitOfWork;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.function.Supplier;

/** One database transaction. The repositories that take part must use the same connection. */
public class JdbcUnitOfWork implements UnitOfWork {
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
            // ATTSND-R21: at this level a driver for IBM i saves every change at once and cannot undo it.
            if (connection.getTransactionIsolation() == Connection.TRANSACTION_NONE) {
                throw new RepositoryException("The connection has no transactions: set an isolation level");
            }
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            T result = runAndCommit(work, autoCommit);
            connection.setAutoCommit(autoCommit);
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
}
