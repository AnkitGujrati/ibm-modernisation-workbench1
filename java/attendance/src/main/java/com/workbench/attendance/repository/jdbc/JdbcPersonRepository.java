package com.workbench.attendance.repository.jdbc;

import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcPersonRepository implements PersonRepository {
    private static final String SELECT = "SELECT AEEMPN, AENAME, AEDEPT FROM ATEMP";

    private final JdbcTable<Person> table;
    private final String find;
    private final String findAll;

    public JdbcPersonRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATEMP", JdbcPersonRepository::read);
        // Every RPG program of the set opens ATEMP for input only, so a locked person holds nobody up.
        find = dialect.readWithoutWaiting(SELECT + " WHERE AEEMPN = ?");
        findAll = dialect.readWithoutWaiting(SELECT + " ORDER BY AEEMPN");
    }

    @Override
    public Optional<Person> find(int number) {
        return table.find(find, number);
    }

    @Override
    public List<Person> findAll() {
        return table.list(findAll);
    }

    private static Person read(ResultSet row) throws SQLException {
        return new Person(row.getInt("AEEMPN"), row.getString("AENAME"), row.getString("AEDEPT"));
    }
}
