package com.workbench.attsnd.support;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;

/** A made-up connection that writes down what it is asked. It shows the SQL; it does not prove that Db2 accepts it. */
public class FakeDatabase {
    /** Every statement, commit, rollback, close and setAutoCommit, in order. */
    public final List<String> calls = new ArrayList<>();
    /** The values of the last statement. */
    public final List<Object> values = new ArrayList<>();
    /** The rows that every query gives. */
    public List<Map<String, Object>> rows = List.of();
    public int changedRows = 1;
    public int isolation = Connection.TRANSACTION_READ_COMMITTED;
    /** Thrown by every statement, if set. */
    public SQLException error;
    /** Thrown by rollback and by close of the connection, if set; the call is written down all the same. */
    public Exception rollbackError;
    public Exception closeError;

    public final Connection connection = fake(Connection.class, (proxy, method, args) -> switch (method.getName()) {
        case "prepareStatement", "prepareCall" -> {
            calls.add((String) args[0]);
            values.clear();
            yield method.getName().equals("prepareCall") ? statement(CallableStatement.class)
                    : statement(PreparedStatement.class);
        }
        case "getTransactionIsolation" -> isolation;
        case "getAutoCommit" -> true;
        case "setAutoCommit" -> {
            calls.add("autoCommit " + args[0]);
            yield null;
        }
        default -> {
            calls.add(method.getName());
            Exception failure = switch (method.getName()) {
                case "rollback" -> rollbackError;
                case "close" -> closeError;
                default -> null;
            };
            if (failure != null) {
                throw failure;
            }
            yield null;
        }
    });

    public final DataSource dataSource = fake(DataSource.class, (proxy, method, args) -> connection);

    private <T extends PreparedStatement> T statement(Class<T> type) {
        return fake(type, (proxy, method, args) -> switch (method.getName()) {
            case "setObject", "setString" -> {
                assertEquals("values are set in order", args[0], values.size() + 1);
                values.add(args[1]);
                yield null;
            }
            case "executeQuery" -> answer(result());
            case "executeUpdate" -> answer(changedRows);
            case "execute" -> answer(false);
            default -> null;
        });
    }

    private Object answer(Object normal) throws SQLException {
        if (error != null) {
            throw error;
        }
        return normal;
    }

    private ResultSet result() {
        int[] at = {-1};
        return fake(ResultSet.class, (proxy, method, args) -> switch (method.getName()) {
            case "next" -> ++at[0] < rows.size();
            case "getInt", "getLong", "getString" -> rows.get(at[0]).get((String) args[0]);
            default -> null;
        });
    }

    private static <T> T fake(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(FakeDatabase.class.getClassLoader(), new Class<?>[] {type}, handler));
    }
}
