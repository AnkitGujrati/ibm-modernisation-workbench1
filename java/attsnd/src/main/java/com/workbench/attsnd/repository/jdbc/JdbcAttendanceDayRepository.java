package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class JdbcAttendanceDayRepository implements AttendanceDayRepository {
    private static final String SELECT = "SELECT ADEMPN, ADDATE, ADTYPE, ADREAS FROM ATDAY";

    private final JdbcTable<AttendanceDay> table;
    private final String findNext;
    private final String find;

    public JdbcAttendanceDayRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATDAY", JdbcAttendanceDayRepository::read);
        // ATTSND-R09: one query for each row, so that a day saved during the run is seen if it is still ahead.
        findNext = dialect.readCommitted(SELECT + " WHERE ADEMPN > ? OR (ADEMPN = ? AND ADDATE > ?)"
                + " ORDER BY ADEMPN, ADDATE FETCH FIRST 1 ROW ONLY");
        find = dialect.readCommitted(SELECT + " WHERE ADEMPN = ? AND ADDATE = ?");
    }

    @Override
    public Optional<AttendanceDay> findNext(DayKey previous) {
        return table.find(findNext, previous.employeeNumber(), previous.employeeNumber(), previous.date());
    }

    @Override
    public Optional<AttendanceDay> find(DayKey key) {
        return table.find(find, key.employeeNumber(), key.date());
    }

    private static AttendanceDay read(ResultSet row) throws SQLException {
        return new AttendanceDay(row.getInt("ADEMPN"), row.getInt("ADDATE"), row.getString("ADTYPE"),
                row.getString("ADREAS"));
    }
}
