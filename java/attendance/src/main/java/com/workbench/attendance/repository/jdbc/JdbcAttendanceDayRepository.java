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
    private static final String SELECT = "SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY";
    private static final String FIND_BETWEEN = SELECT + " WHERE ADEMPN = ? AND ADDATE BETWEEN ? AND ? ORDER BY ADDATE";
    private static final String FIND = SELECT + " WHERE ADEMPN = ? AND ADDATE = ?";
    private static final String INSERT = "INSERT INTO ATDAY (ADEMPN, ADDATE, ADTYPE, ADREAS) VALUES (?, ?, ?, ?)";
    private static final String UPDATE = "UPDATE ATDAY SET ADTYPE = ?, ADREAS = ? WHERE ADEMPN = ? AND ADDATE = ?";
    private static final String DELETE = "DELETE FROM ATDAY WHERE ADEMPN = ? AND ADDATE = ?";

    private final JdbcTable<AttendanceDay> table;
    private final String findBetween;
    private final String findForUpdate;

    public JdbcAttendanceDayRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATDAY", JdbcAttendanceDayRepository::read);
        // ATTCNT-R02: the RPG opens ATDAY for input only, so counting locks nothing and waits for nobody.
        findBetween = dialect.readWithoutWaiting(FIND_BETWEEN);
        // ATTENT-R15: a day found by the entry stays locked until the whole entry is saved.
        findForUpdate = dialect.lockUntilCommit(FIND);
    }

    @Override
    public List<AttendanceDay> findBetween(int employeeNumber, int firstDate, int lastDate) {
        return table.list(findBetween, employeeNumber, firstDate, lastDate);
    }

    @Override
    public Optional<AttendanceDay> findForUpdate(AttendanceDayKey key) {
        return table.find(findForUpdate, key.employeeNumber(), key.date());
    }

    @Override
    public void add(AttendanceDay day) {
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
