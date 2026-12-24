package com.workbench.payroll.service;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.repository.AuditLogRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;

/** AUDLOGR-R04: keeps nothing between calls. */
public class AuditLogService implements AuditLogger {
    private final AuditLogRepository auditLog;
    private final Clock clock;
    private final String user;

    /**
     * @param clock tells the current date
     * @param user the user who started the job
     */
    public AuditLogService(AuditLogRepository auditLog, Clock clock, String user) {
        this.auditLog = auditLog;
        this.clock = clock;
        this.user = user;
    }

    @Override
    public void log(int recordKey, String action) {
        // AUDLOGR-R03: the current date at the time of the call, not the job date.
        LocalDate today = LocalDate.now(clock);
        // AUDLOGR-R01: the old and new value are always zero.
        // AUDLOGR-R02: the user of the job.
        auditLog.add(new AuditRecord(recordKey, BigDecimal.ZERO, BigDecimal.ZERO, today, action, user));
    }
}
