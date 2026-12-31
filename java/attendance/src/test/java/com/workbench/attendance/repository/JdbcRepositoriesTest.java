package com.workbench.attendance.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.jdbc.JdbcAttendanceDayRepository;
import com.workbench.attendance.repository.jdbc.JdbcPersonRepository;
import com.workbench.attendance.repository.jdbc.JdbcUnitOfWork;
import com.workbench.attendance.repository.jdbc.SqlDialect;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Optional;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

/** Every SQL statement once, on H2. */
public class JdbcRepositoriesTest {
    private Connection connection;

    @Before
    public void open() throws SQLException, IOException {
        try {
            Class.forName("org.h2.Driver");
        } catch (ClassNotFoundException e) {
            if ("true".equals(System.getenv("CI"))) {
                throw new AssertionError("CI must run the database tests, but there is no H2 driver", e);
            }
            Assume.assumeNoException("no H2 driver here", e);
        }
        connection = DriverManager.getConnection("jdbc:h2:mem:");
        try (InputStream in = getClass().getResourceAsStream("/schema.sql");
                Statement statement = connection.createStatement()) {
            statement.execute(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @After
    public void close() throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }

    @Test
    public void daysAreAddedReadChangedAndDeleted() {
        JdbcAttendanceDayRepository days = new JdbcAttendanceDayRepository(connection, SqlDialect.H2);
        AttendanceDay leave = new AttendanceDay(1001, 20260430, "L", "FAMILY");
        AttendanceDay home = new AttendanceDay(1001, 20260430, "W", "");
        UnitOfWork unitOfWork = new JdbcUnitOfWork(connection);
        unitOfWork.execute(() -> days.insert(leave));
        assertThrows(RepositoryException.class, () -> unitOfWork.execute(() -> days.insert(home)));
        assertEquals(List.of(leave), days.findByEmployee(1001, 20260400, 20260499));
        assertEquals(List.of(), days.findByEmployee(1001, 20260500, 20260499));
        unitOfWork.execute(() -> days.update(home));
        assertEquals(Optional.of(home), unitOfWork.execute(() -> days.findForUpdate(home.key())));
        unitOfWork.execute(() -> days.delete(home.key()));
        assertEquals(Optional.empty(), unitOfWork.execute(() -> days.findForUpdate(home.key())));
    }

    @Test
    public void peopleComeInOrderOfNumber() throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO ATEMP VALUES (1003, 'Chen Li', 'HR'), (1001, 'Asha Rao', 'FIN')");
        }
        JdbcPersonRepository people = new JdbcPersonRepository(connection, SqlDialect.H2);
        Person asha = new Person(1001, "Asha Rao", "FIN");
        assertEquals(List.of(asha, new Person(1003, "Chen Li", "HR")), people.findAll());
        assertEquals(Optional.of(asha), people.find(1001));
        assertEquals(Optional.empty(), people.find(1002));
    }
}
