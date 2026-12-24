package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.model.TimeCardKey;
import com.workbench.payroll.repository.TimeCardRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Finds the next key first and then locks that one row, because databases differ in whether they accept
 * FOR UPDATE together with ORDER BY and FETCH FIRST.
 */
public class JdbcTimeCardRepository implements TimeCardRepository {
    private static final String IN_KEY_ORDER = " ORDER BY TCWEEK, TCEMPN FETCH FIRST 1 ROW ONLY";
    private static final String FIRST_KEY = "SELECT TCWEEK, TCEMPN FROM TIMECARD" + IN_KEY_ORDER;
    private static final String NEXT_KEY =
            "SELECT TCWEEK, TCEMPN FROM TIMECARD WHERE TCWEEK > ? OR (TCWEEK = ? AND TCEMPN > ?)" + IN_KEY_ORDER;
    private static final String LOCK =
            "SELECT TCEMPN, TCWEEK, TCHRS, TCOT, TCSTAT FROM TIMECARD WHERE TCWEEK = ? AND TCEMPN = ? FOR UPDATE";
    private static final String UPDATE =
            "UPDATE TIMECARD SET TCHRS = ?, TCOT = ?, TCSTAT = ? WHERE TCWEEK = ? AND TCEMPN = ?";

    private final JdbcTable<TimeCard> cards;
    private final JdbcTable<TimeCardKey> keys;

    public JdbcTimeCardRepository(Connection connection) {
        cards = new JdbcTable<>(connection, "TIMECARD", JdbcTimeCardRepository::read);
        keys = new JdbcTable<>(connection, "TIMECARD",
                row -> new TimeCardKey(row.getInt("TCWEEK"), row.getInt("TCEMPN")));
    }

    @Override
    public Optional<TimeCard> firstForUpdate() {
        return lockFrom(keys.find(FIRST_KEY));
    }

    @Override
    public Optional<TimeCard> nextForUpdate(TimeCardKey previous) {
        return lockFrom(keyAfter(previous));
    }

    @Override
    public void update(TimeCard card) {
        cards.changeOne(UPDATE, card.normalHours(), card.overtimeHours(), card.status(), card.week(),
                card.employeeNumber());
    }

    /** Locks the card with this key, or a later one if another job deleted it in the meantime. */
    private Optional<TimeCard> lockFrom(Optional<TimeCardKey> start) {
        Optional<TimeCardKey> key = start;
        while (key.isPresent()) {
            Optional<TimeCard> card = cards.find(LOCK, key.get().week(), key.get().employeeNumber());
            if (card.isPresent()) {
                return card;
            }
            key = keyAfter(key.get());
        }
        return Optional.empty();
    }

    private Optional<TimeCardKey> keyAfter(TimeCardKey previous) {
        return keys.find(NEXT_KEY, previous.week(), previous.week(), previous.employeeNumber());
    }

    private static TimeCard read(ResultSet row) throws SQLException {
        return new TimeCard(row.getInt("TCEMPN"), row.getInt("TCWEEK"), row.getBigDecimal("TCHRS"),
                row.getBigDecimal("TCOT"), row.getString("TCSTAT"));
    }
}
