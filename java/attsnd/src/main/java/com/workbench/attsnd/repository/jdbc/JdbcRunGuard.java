package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.repository.RepositoryException;
import com.workbench.attsnd.repository.RunGuard;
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
     */
    @Override
    public <T> Optional<T> runAlone(Supplier<T> run) {
        // Closing the connection ends its transaction and gives up the lock.
        try (Connection connection = database.getConnection()) {
            connection.setAutoCommit(false);
            return lockRow(connection) ? Optional.of(run.get()) : Optional.empty();
        } catch (SQLException e) {
            throw new RepositoryException("The lock on ATRUN failed", e);
        }
    }

    private boolean lockRow(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(dialect.lockUntilCommit(SELECT));
                ResultSet row = statement.executeQuery()) {
            if (!row.next()) {
                throw new RepositoryException("ATRUN has no row for ATTSND, see ATOUT.sql");
            }
            return true;
        } catch (SQLException e) {
            if (dialect.isRowInUse(e)) {
                return false;
            }
            throw e;
        }
    }
}
