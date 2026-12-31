package com.workbench.custlst.repository.jdbc;

import com.workbench.custlst.model.Customer;
import com.workbench.custlst.repository.CustomerOrder;
import com.workbench.custlst.repository.CustomerRepository;
import com.workbench.custlst.repository.RepositoryException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Reads CUSTMAST in standard SQL. It has not been run on Db2 for i.
 *
 * <p>The isolation level of the connection decides whether a read waits for a row that another job has locked. The
 * RPG reads without commitment control and does not wait.
 */
public class JdbcCustomerRepository implements CustomerRepository {
    /** CUSTLST-R02: without FOR UPDATE because nothing is changed, and without ORDER BY, see {@link #forEach}. */
    private static final String SELECT_ALL = "SELECT CMCUST, CMNAME, CMREGN, CMSTAT, CMBAL FROM CUSTMAST";

    private final Connection connection;

    public JdbcCustomerRepository(Connection connection) {
        this.connection = connection;
    }

    /**
     * CUSTLST-R02: the rows are sorted here and not with ORDER BY CMREGN, because the text order of a database depends
     * on its settings. The cost: every customer is in memory, five columns each, and the first one is passed on only
     * after the last one is read. The listing keeps all customers in memory anyway.
     */
    @Override
    public void forEach(Consumer<Customer> action) {
        List<Customer> customers = readAll();
        customers.sort(CustomerOrder.BY_REGION);
        customers.forEach(action);
    }

    private List<Customer> readAll() {
        List<Customer> customers = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_ALL);
                ResultSet row = statement.executeQuery()) {
            while (row.next()) {
                customers.add(read(row));
            }
        } catch (SQLException e) {
            throw new RepositoryException("CUSTMAST could not be read", e);
        }
        return customers;
    }

    private static Customer read(ResultSet row) throws SQLException {
        return new Customer(row.getInt("CMCUST"), row.getString("CMNAME"), row.getString("CMREGN"),
                row.getString("CMSTAT"), row.getBigDecimal("CMBAL"));
    }
}
