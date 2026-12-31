package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.repository.RepositoryException;
import com.workbench.attsnd.repository.RunGuard;
import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import java.util.function.Supplier;
import javax.sql.DataSource;

/**
 * ATTSND-R23, changed: a run keeps the row of ATRUN locked from start to end.
 *
 * <p>The lock is on a connection of its own, because the run commits after each day and a commit gives up locks. When
 * the run breaks off, even without any clean-up, the database ends the connection and with it the lock.
 */
public class JdbcRunGuard implements RunGuard {
    private static final Logger LOG = System.getLogger(JdbcRunGuard.class.getName());
    private static final String SELECT = "SELECT ARPGM FROM ATRUN WHERE ARPGM = 'ATTSND'";

    private final DataSource database;
    private final SqlDialect dialect;

    public JdbcRunGuard(DataSource database, SqlDialect dialect) {
        this.database = database;
        this.dialect = dialect;
    }

    /**
     * A second run first waits as long as the database waits for a locked row. If the first run ends within that time,
     * the second one starts after it.
     *
     * <p>Something else that holds the table for that long, such as a save, gives an empty result too: the database
     * says only that the row or the table is in use, not by whom.
     */
    @Override
    public <T> Optional<T> runAlone(Supplier<T> run) {
        Connection connection = connect();
        Optional<T> result;
        try {
            result = lockRow(connection) ? Optional.of(run.get()) : Optional.empty();
        } catch (RuntimeException | Error failure) {
            try {
                release(connection);
            } catch (SQLException | RuntimeException releaseFailure) {
                failure.addSuppressed(releaseFailure);
            }
            throw failure;
        }
        try {
            release(connection);
        } catch (SQLException | RuntimeException e) {
            // The messages are sent all the same, so the caller still gets the result.
            LOG.log(Level.WARNING, "The lock on ATRUN could not be given up properly after the run", e);
        }
        return result;
    }

    private Connection connect() {
        try {
            return database.getConnection();
        } catch (SQLException e) {
            throw new RepositoryException("There is no connection for the lock on ATRUN", e);
        }
    }

    /**
     * Ends the transaction, which gives up the lock, and closes the connection, also if ending the transaction fails.
     *
     * <p>Closing alone is not enough: some drivers refuse it inside a transaction, and a connection pool may keep the
     * connection open with the lock.
     */
    private static void release(Connection connection) throws SQLException {
        try (connection) {
            connection.rollback();
        }
    }

    /** Returns false if the row is in use. */
    private boolean lockRow(Connection connection) {
        try {
            connection.setAutoCommit(false);
            // At this level a driver for IBM i does not keep the lock.
            if (connection.getTransactionIsolation() == Connection.TRANSACTION_NONE) {
                throw new RepositoryException(
                        "The connection for the lock on ATRUN has no transactions: set an isolation level");
            }
            readRow(connection);
            return true;
        } catch (SQLException e) {
            if (dialect.isRowInUse(e)) {
                return false;
            }
            throw new RepositoryException("The lock on ATRUN failed", e);
        }
    }

    private void readRow(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(dialect.lockUntilCommit(SELECT));
                ResultSet row = statement.executeQuery()) {
            if (!row.next()) {
                throw new RepositoryException("ATRUN has no row for ATTSND, see ATOUT.sql");
            }
        }
    }
}
