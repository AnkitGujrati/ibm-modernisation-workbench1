package com.workbench.vndlst.repository.jdbc;

import com.workbench.vndlst.model.Vendor;
import com.workbench.vndlst.repository.RepositoryException;
import com.workbench.vndlst.repository.VendorRepository;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.Consumer;

/**
 * Reads VENDMAST in standard SQL. It has not been run on Db2 for i.
 *
 * <p>The isolation level of the connection decides whether a read waits for a row that another job has locked. The
 * RPG reads without commitment control and does not wait.
 */
public class JdbcVendorRepository implements VendorRepository {
    /** VNDLST-R03: in order of the key, and without FOR UPDATE because nothing is changed. */
    private static final String SELECT_ALL = "SELECT VMVEND, VMNAME, VMSTAT, VMBAL FROM VENDMAST ORDER BY VMVEND";

    private final Connection connection;

    public JdbcVendorRepository(Connection connection) {
        this.connection = connection;
    }

    @Override
    public void forEach(Consumer<Vendor> action) {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
                ResultSet row = statement.executeQuery()) {
            while (row.next()) {
                action.accept(read(row));
            }
        } catch (SQLException e) {
            throw new RepositoryException("VENDMAST could not be read", e);
        }
    }

    private static Vendor read(ResultSet row) throws SQLException {
        return new Vendor(row.getInt("VMVEND"), row.getString("VMNAME"), row.getString("VMSTAT"),
                row.getBigDecimal("VMBAL"));
    }
}
