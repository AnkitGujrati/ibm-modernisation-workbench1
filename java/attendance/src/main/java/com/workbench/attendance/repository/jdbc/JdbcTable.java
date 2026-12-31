package com.workbench.attendance.repository.jdbc;

import com.workbench.attendance.repository.RepositoryException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** The JDBC handling that all repositories share. */
class JdbcTable<R> {

    /** Turns the current row of a result into a record. */
    interface RowReader<R> {
        R read(ResultSet row) throws SQLException;
    }

    private final Connection connection;
    private final String name;
    private final RowReader<R> rowReader;

    JdbcTable(Connection connection, String name, RowReader<R> rowReader) {
        this.connection = connection;
        this.name = name;
        this.rowReader = rowReader;
    }

    List<R> list(String sql, Object... parameters) {
        try (PreparedStatement statement = prepare(sql, parameters); ResultSet result = statement.executeQuery()) {
            List<R> rows = new ArrayList<>();
            while (result.next()) {
                rows.add(rowReader.read(result));
            }
            return rows;
        } catch (SQLException e) {
            throw new RepositoryException(name + " could not be read", e);
        }
    }

    Optional<R> find(String sql, Object... parameters) {
        return list(sql, parameters).stream().findFirst();
    }

    /** Runs an insert, update or delete that must change exactly one row. */
    void changeOne(String sql, Object... parameters) {
        try (PreparedStatement statement = prepare(sql, parameters)) {
            int changed = statement.executeUpdate();
            if (changed != 1) {
                throw new RepositoryException(name + ": expected to change one row but changed " + changed);
            }
        } catch (SQLException e) {
            throw new RepositoryException(name + " could not be changed", e);
        }
    }

    private PreparedStatement prepare(String sql, Object... parameters) throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }
            return statement;
        } catch (SQLException | RuntimeException e) {
            statement.close();
            throw e;
        }
    }
}
