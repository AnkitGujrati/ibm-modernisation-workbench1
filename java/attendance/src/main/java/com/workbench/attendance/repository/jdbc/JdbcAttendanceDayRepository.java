package com.workbench.attendance.repository.jdbc;

import com.workbench.attendance.model.AttendanceDay;
import com.workbench.attendance.model.AttendanceDayKey;
import com.workbench.attendance.repository.AttendanceDayRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class JdbcAttendanceDayRepository implements AttendanceDayRepository {
    private static final String SELECT = "SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY WHERE ADEMPN = ?";
    private static final String INSERT = "INSERT INTO ATDAY (ADEMPN, ADDATE, ADTYPE, ADREAS) VALUES (?, ?, ?, ?)";
    private static final String UPDATE = "UPDATE ATDAY SET ADTYPE = ?, ADREAS = ? WHERE ADEMPN = ? AND ADDATE = ?";
    private static final String DELETE = "DELETE FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?";

    private final JdbcTable<AttendanceDay> table;
    private final String findByEmployee;
    private final String findForUpdate;

    public JdbcAttendanceDayRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATDAY", JdbcAttendanceDayRepository::read);
        // ATTCNT-R02: counting reads without locks.
        findByEmployee = dialect.readWithoutWaiting(SELECT + " AND ADDATE BETWEEN ? AND ? ORDER BY ADDATE");
        // ATTENT-R15: an existing row is locked from here to its update or delete.
        findForUpdate = dialect.lockUntilCommit(SELECT + " AND ADDATE = ?");
    }

    @Override
    public List<AttendanceDay> findByEmployee(int employeeNumber, int firstDate, int lastDate) {
        return table.list(findByEmployee, employeeNumber, firstDate, lastDate);
    }

    @Override
    public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
        return table.find(findForUpdate, key.employeeNumber(), key.date());
    }

    @Override
    public void insert(AttendanceDay day) {
        table.changeOne(INSERT, day.employeeNumber(), day.date(), day.type(), day.reason());
    }

    @Override
    public void update(AttendanceDay day) {
        table.changeOne(UPDATE, day.type(), day.reason(), day.employeeNumber(), day.date());
    }

    @Override
    public void delete(AttendanceDayKey key) {
        table.changeOne(DELETE, key.employeeNumber(), key.date());
    }

    private static AttendanceDay read(ResultSet row) throws SQLException {
        return new AttendanceDay(row.getInt("ADEMPN"), row.getInt("ADDATE"), row.getString("ADTYPE"),
                row.getString("ADREAS"));
    }
}
