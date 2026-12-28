package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.repository.EmployeeRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class JdbcEmployeeRepository implements EmployeeRepository {
    private static final String FIND =
            "SELECT EMEMPN, EMNAME, EMDEPT, EMRATE, EMSTAT, EMTYPE, EMSAL FROM EMPMAST WHERE EMEMPN = ?";
    private static final String UPDATE =
            "UPDATE EMPMAST SET EMNAME = ?, EMDEPT = ?, EMRATE = ?, EMSTAT = ?, EMTYPE = ?, EMSAL = ?"
                    + " WHERE EMEMPN = ?";

    private final JdbcTable<Employee> table;
    private final String find;
    private final String findForUpdate;

    public JdbcEmployeeRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "EMPMAST", JdbcEmployeeRepository::read);
        // PAYCALC-R02, PAYREG-R02: the RPG opens EMPMAST for input only, so a locked employee does not hold up payroll.
        find = dialect.readWithoutWaiting(FIND);
        // EMPMNT-R10: reserved until the unit of work ends, also when nothing is changed.
        findForUpdate = dialect.lockUntilCommit(FIND);
    }

    @Override
    public Optional<Employee> find(int number) {
        return table.find(find, number);
    }

    @Override
    public Optional<Employee> findForUpdate(int number) {
        return table.find(findForUpdate, number);
    }

    @Override
    public void update(Employee employee) {
        table.changeOne(UPDATE, employee.name(), employee.department(), employee.hourlyRate(), employee.status(),
                employee.type(), employee.yearlySalary(), employee.number());
    }

    private static Employee read(ResultSet row) throws SQLException {
        return new Employee(row.getInt("EMEMPN"), row.getString("EMNAME"), row.getString("EMDEPT"),
                row.getBigDecimal("EMRATE"), row.getString("EMSTAT"), row.getString("EMTYPE"),
                row.getBigDecimal("EMSAL"));
    }
}
