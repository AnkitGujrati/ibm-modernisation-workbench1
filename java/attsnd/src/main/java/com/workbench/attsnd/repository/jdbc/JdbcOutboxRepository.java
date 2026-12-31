package com.workbench.attsnd.repository.jdbc;

import com.workbench.attsnd.model.NumericDate;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.OutboxRepository;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

public class JdbcOutboxRepository implements OutboxRepository {
    private static final String SELECT = "SELECT AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT FROM ATOUT";
    private static final String INSERT =
            "INSERT INTO ATOUT (AOSEQ, AOEMPN, AODATE, AOCNT, AOTEXT, AOSENT) VALUES (?, ?, ?, ?, ?, ?)";
    private static final String MARK_SENT = "UPDATE ATOUT SET AOSENT = ? WHERE AOSEQ = ? AND AOSENT = 0";

    private final JdbcTable<OutboxMessage> table;
    private final String findLast;
    private final String findUnsent;

    public JdbcOutboxRepository(Connection connection, SqlDialect dialect) {
        table = new JdbcTable<>(connection, "ATOUT", JdbcOutboxRepository::read);
        findLast = dialect.readCommitted(SELECT + " ORDER BY AOSEQ DESC FETCH FIRST 1 ROW ONLY");
        findUnsent = dialect.readCommitted(SELECT + " WHERE AOSENT = 0 ORDER BY AOSEQ");
    }

    @Override
    public OutboxMessage add(SentDay day, String text) {
        long last = table.find(findLast).map(OutboxMessage::sequence).orElse(0L);
        OutboxMessage message = OutboxMessage.unsent(last + 1, day, text);
        table.changeOne(INSERT, message.sequence(), message.employeeNumber(), message.date(), message.messageCount(),
                message.text(), message.sentAt());
        return message;
    }

    @Override
    public List<OutboxMessage> findUnsent() {
        return table.list(findUnsent);
    }

    @Override
    public void markSent(OutboxMessage message, LocalDateTime moment) {
        table.changeOne(MARK_SENT, NumericDate.of(moment), message.sequence());
    }

    private static OutboxMessage read(ResultSet row) throws SQLException {
        return new OutboxMessage(row.getLong("AOSEQ"), row.getInt("AOEMPN"), row.getInt("AODATE"), row.getInt("AOCNT"),
                row.getString("AOTEXT"), row.getLong("AOSENT"));
    }
}
