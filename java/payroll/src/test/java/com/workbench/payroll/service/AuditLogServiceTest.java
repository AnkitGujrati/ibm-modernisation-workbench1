package com.workbench.payroll.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.payroll.model.AuditRecord;
import com.workbench.payroll.support.EveryStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.Test;

/** Expected values worked out from AUDLOGR.rpgle and AUDITLOG.pf. */
public class AuditLogServiceTest extends EveryStore {
    /** AUDLOGR L16 clears the record, L17-L18 set key and action; ALOLD and ALNEW therefore stay 0. */
    @Test
    public void writesKeyAndActionAndLeavesBothValuesZero() {
        new AuditLogService(db.auditLog(), at("2026-12-25T00:10:00Z", ZoneOffset.UTC), "PAYCLERK").log(17, "PAYRATE");

        assertEquals(List.of(new AuditRecord(
                17, dec("0.00"), dec("0.00"), LocalDate.of(2026, 12, 25), "PAYRATE", "PAYCLERK")), db.allAuditLog());
    }

    /** L12-L13, L19: ALUSER is the 10 characters of the job user. ALACTN is 10A, ALCUST 7P 0. */
    @Test
    public void fullLengthKeyActionAndUserFit() {
        new AuditLogService(db.auditLog(), at("2026-12-25T12:00:00Z", ZoneOffset.UTC), "USERNAME10")
                .log(9999999, "ACTION7890");

        AuditRecord row = db.allAuditLog().get(0);
        assertEquals(9999999, row.recordKey());
        assertEquals("ACTION7890", row.action());
        assertEquals("USERNAME10", row.user());
    }

    /** L13: jobUser is char(10), so no job has a longer user. It is refused at the start, not when a rate is saved. */
    @Test
    public void aUserNameOfMoreThanTenCharactersIsRefusedAtTheStart() {
        Clock clock = at("2026-12-25T12:00:00Z", ZoneOffset.UTC);
        assertThrows(RuntimeException.class, () -> new AuditLogService(db.auditLog(), clock, "USERNAME101"));

        // Blanks that fill up the 10 characters do not count.
        new AuditLogService(db.auditLog(), clock, "PAYCLERK  ").log(1, "PAYRATE");
        assertEquals("PAYCLERK", db.allAuditLog().get(0).user());
    }

    /** L20: %date() is the local date at the moment of the call. 19:00 UTC on the 24th is 00:30 on the 25th there. */
    @Test
    public void usesTheLocalDateOfTheCall() {
        Clock clock = at("2026-12-24T19:00:00Z", ZoneId.of("Asia/Kolkata"));
        new AuditLogService(db.auditLog(), clock, "PAYCLERK").log(1, "PAYRATE");

        assertEquals(LocalDate.of(2026, 12, 25), db.allAuditLog().get(0).date());
    }

    /** L16, L22: the program stays loaded, but the record is cleared, so nothing carries over to the next call. */
    @Test
    public void aSecondCallAddsItsOwnRowAndKeepsNothing() {
        AuditLogService service =
                new AuditLogService(db.auditLog(), at("2026-12-25T12:00:00Z", ZoneOffset.UTC), "PAYCLERK");
        service.log(1, "PAYRATE");
        service.log(2, "");

        List<AuditRecord> rows = db.allAuditLog();
        assertEquals(2, rows.size());
        assertEquals(1, rows.get(0).recordKey());
        assertEquals("PAYRATE", rows.get(0).action());
        assertEquals(2, rows.get(1).recordKey());
        assertEquals("", rows.get(1).action());
    }

    private static Clock at(String instant, ZoneId zone) {
        return Clock.fixed(Instant.parse(instant), zone);
    }
}
