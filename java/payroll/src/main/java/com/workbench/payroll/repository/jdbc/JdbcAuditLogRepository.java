package com.workbench.payroll.repository.jdbc;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.repository.AuditLogRepository;
import java.sql.Connection;
import java.sql.Date;

public class JdbcAuditLogRepository implements AuditLogRepository {
    private static final String INSERT =
            "INSERT INTO AUDITLOG (ALCUST, ALOLD, ALNEW, ALDATE, ALACTN, ALUSER) VALUES (?, ?, ?, ?, ?, ?)";

    private final JdbcTable<AuditRecord> table;

    public JdbcAuditLogRepository(Connection connection) {
        table = new JdbcTable<>(connection, "AUDITLOG", row -> new AuditRecord(
                row.getInt("ALCUST"), row.getBigDecimal("ALOLD"), row.getBigDecimal("ALNEW"),
                row.getDate("ALDATE").toLocalDate(), row.getString("ALACTN"), row.getString("ALUSER")));
    }

    @Override
    public void add(AuditRecord auditRecord) {
        table.changeOne(INSERT, auditRecord.recordKey(), auditRecord.oldValue(), auditRecord.newValue(),
                Date.valueOf(auditRecord.date()), auditRecord.action(), auditRecord.user());
    }
}
