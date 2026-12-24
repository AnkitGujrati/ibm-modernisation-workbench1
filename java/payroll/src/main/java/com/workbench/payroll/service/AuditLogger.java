package com.workbench.payroll.service;

/** Records that somebody changed a master record. Replaces RPG program AUDLOGR. */
public interface AuditLogger {
    /**
     * @param recordKey key of the changed record, at most 7 digits
     * @param action what was done, at most 10 characters
     */
    void log(int recordKey, String action);
}
