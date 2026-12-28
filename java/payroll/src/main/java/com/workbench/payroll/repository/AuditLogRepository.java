package com.workbench.payroll.repository;

import com.workbench.payroll.model.AuditRecord;

/** AUDITLOG, the audit log. */
public interface AuditLogRepository {
    void add(AuditRecord auditRecord);
}
