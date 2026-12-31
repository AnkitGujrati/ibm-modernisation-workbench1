package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.SentDayRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class JdbcSentDayRepository implements SentDayRepository {
    private static final String SELECT =
            "SELECT ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST FROM ATSENT";
    private static final String INSERT = "INSERT INTO ATSENT (ASEMPN, ASDATE, ASTYPE, ASREAS, ASSTAT, ASCNT, ASLAST)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)";
    private static final String UPDATE = "UPDATE ATSENT SET ASTYPE = ?, ASREAS = ?, ASSTAT = ?, ASCNT = ?, ASLAST = ?"
            + " WHERE ASEMPN = ? AND ASDATE = ?";

    private final JdbcTable<SentDay> table;
    private final String findNext;
    private final String findForUpdate;

    public JdbcSentDayRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATSENT", JdbcSentDayRepository::read);
        findNext = dialect.readCommitted(SELECT + " WHERE ASEMPN > ? OR (ASEMPN = ? AND ASDATE > ?)"
                + " ORDER BY ASEMPN, ASDATE FETCH FIRST 1 ROW ONLY");
        findForUpdate = dialect.lockUntilCommit(SELECT + " WHERE ASEMPN = ? AND ASDATE = ?");
    }

    @Override
    public Optional<SentDay> findNext(DayKey previous) {
        return table.find(findNext, previous.employeeNumber(), previous.employeeNumber(), previous.date());
    }

    @Override
    public Optional<SentDay> findForUpdate(DayKey key) {
        return table.find(findForUpdate, key.employeeNumber(), key.date());
    }

    @Override
    public void insert(SentDay day) {
        table.changeOne(INSERT, day.employeeNumber(), day.date(), day.type(), day.reason(), day.status(),
                day.messageCount(), day.lastSent());
    }

    @Override
    public void update(SentDay day) {
        table.changeOne(UPDATE, day.type(), day.reason(), day.status(), day.messageCount(), day.lastSent(),
                day.employeeNumber(), day.date());
    }

    private static SentDay read(ResultSet row) throws SQLException {
        return new SentDay(row.getInt("ASEMPN"), row.getInt("ASDATE"), row.getString("ASTYPE"),
                row.getString("ASREAS"), row.getString("ASSTAT"), row.getInt("ASCNT"), row.getInt("ASLAST"));
    }
}
