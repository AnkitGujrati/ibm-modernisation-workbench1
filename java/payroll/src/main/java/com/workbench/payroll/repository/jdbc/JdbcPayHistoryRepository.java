package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.PayRecord;
import com.workbench.payroll.repository.PayHistoryRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public class JdbcPayHistoryRepository implements PayHistoryRepository {
    private static final String INSERT =
            "INSERT INTO PAYHIST (PYEMPN, PYWEEK, PYGROS, PYTAX, PYNET) VALUES (?, ?, ?, ?, ?)";
    private static final String FIND_BY_WEEK =
            "SELECT PYEMPN, PYWEEK, PYGROS, PYTAX, PYNET FROM PAYHIST WHERE PYWEEK = ? ORDER BY ";

    private final JdbcTable<PayRecord> table;
    private final String findByWeek;

    public JdbcPayHistoryRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "PAYHIST", JdbcPayHistoryRepository::read);
        // Saved rows only: since PAYCALC-R13 a failed card is undone, and pay that was undone must not be posted.
        findByWeek = dialect.readCommitted(FIND_BY_WEEK + dialect.payHistoryArrivalOrder());
    }

    @Override
    public void add(PayRecord payRecord) {
        table.changeOne(INSERT, payRecord.employeeNumber(), payRecord.week(), payRecord.gross(), payRecord.tax(),
                payRecord.net());
    }

    @Override
    public List<PayRecord> findByWeek(int week) {
        return table.list(findByWeek, week);
    }

    private static PayRecord read(ResultSet row) throws SQLException {
        return new PayRecord(row.getInt("PYEMPN"), row.getInt("PYWEEK"), row.getBigDecimal("PYGROS"),
                row.getBigDecimal("PYTAX"), row.getBigDecimal("PYNET"));
    }
}
