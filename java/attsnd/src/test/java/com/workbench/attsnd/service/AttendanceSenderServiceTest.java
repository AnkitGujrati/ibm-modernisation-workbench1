package com.workbench.attsnd.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.support.HrMessageReader;
import com.workbench.attsnd.support.HrSystem;
import com.workbench.attsnd.support.Job;
import com.workbench.attsnd.support.MemoryStore;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.Test;

/**
 * Which days are sent, in which order and with which number. The line numbers are those of ATTSND. The rows of ATSENT
 * with 12302026 were written by the RPG on 30 December (ATTSND-R15).
 */
public class AttendanceSenderServiceTest {
    private static final int OLD = 12302026;

    private final Job job = new Job(new MemoryStore());

    private List<SentDay> atsent() {
        return job.store.allSentDays();
    }

    private static SentDay row(int employee, int date, String type, String reason, String status, int count, int last) {
        return new SentDay(employee, date, type, reason, status, count, last);
    }

    /** ATTSND-R02, L27 to L47: no ATSENT row gives a new day, number 1, and all seven fields are written. */
    @Test
    public void aDayThatWasNeverSentIsNew() {
        job.day(1001, 20260414, "W", "Work from home");
        assertEquals(List.of("Process 0001001-20260414-00001 WFH Work from home"), job.runAndRead());
        assertEquals(List.of(row(1001, 20260414, "W", "Work from home", "S", 1, 20261231)), atsent());
    }

    /** ATTSND-R01, L24 to L26: past and future days, a Sunday (5 April 2026), and a person without days before. */
    @Test
    public void everyDayInTheTableIsSentWhateverItsDate() {
        job.day(1, 19990101, "L", "").day(1, 20260405, "W", "").day(9999999, 20991231, "L", "");
        assertEquals(List.of("Process 0000001-19990101-00001 LEAVE ", "Process 0000001-20260405-00001 WFH ",
                "Process 9999999-20991231-00001 LEAVE "), job.runAndRead());
    }

    /** ATTSND-R03, L34 to L36: equal type and reason and status S. The row keeps its number and its old date. */
    @Test
    public void anUnchangedDayIsNotSentAgain() {
        job.day(1001, 20260414, "L", "FAMILY").sent(1001, 20260414, "L", "FAMILY", "S", 3, OLD);
        assertEquals(0, job.run().messagesSent());
        assertEquals(List.of(), job.queue);
        assertEquals(List.of(row(1001, 20260414, "L", "FAMILY", "S", 3, OLD)), atsent());
        assertEquals(List.of(), job.store.allMessages());
    }

    /** ATTSND-R04, L35: only the type differs. */
    @Test
    public void anotherTypeIsAChange() {
        job.day(1001, 20260414, "W", "FAMILY").sent(1001, 20260414, "L", "FAMILY", "S", 1, OLD);
        assertEquals(List.of("Change 0001001-20260414-00002 WFH FAMILY"), job.runAndRead());
        assertEquals(List.of(row(1001, 20260414, "W", "FAMILY", "S", 2, 20261231)), atsent());
    }

    /** ATTSND-R04, L36: only the reason differs, also when only in small letters, in the last of 30 characters or empty. */
    @Test
    public void anotherReasonIsAChange() {
        String thirty = "ABCDEFGHIJKLMNOPQRSTUVWXYZ123";
        job.day(1, 20260401, "L", "FAMILY").sent(1, 20260401, "L", "Family", "S", 1, OLD)
                .day(2, 20260401, "L", thirty + "4").sent(2, 20260401, "L", thirty + "5", "S", 1, OLD)
                .day(3, 20260401, "L", "").sent(3, 20260401, "L", "SICK", "S", 1, OLD);
        assertEquals(List.of("Change 0000001-20260401-00002 LEAVE FAMILY",
                "Change 0000002-20260401-00002 LEAVE " + thirty + "4", "Change 0000003-20260401-00002 LEAVE "),
                job.runAndRead());
    }

    /** ATTSND-R04: a blank in front is a change, and ATSENT keeps it; the field is filled with blanks at the end. */
    @Test
    public void aBlankInFrontIsAChangeAndABlankAtTheEndIsNot() {
        job.day(1, 20260401, "L", " SICK").sent(1, 20260401, "L", "SICK", "S", 1, OLD)
                .day(2, 20260401, "L", "SICK  ").sent(2, 20260401, "L", "SICK", "S", 1, OLD);
        assertEquals(List.of("Change 0000001-20260401-00002 LEAVE SICK"), job.runAndRead());
        assertEquals(" SICK", atsent().get(0).reason());
        assertEquals("not sent every evening", 0, job.run().messagesSent());
    }

    /** ATTSND-R06, L58 to L64: type and reason as last sent; the row stays, with X. */
    @Test
    public void aDeletedDayIsCancelled() {
        job.sent(1001, 20260414, "L", "SICK", "S", 4, OLD);
        assertEquals(List.of("Cancel 0001001-20260414-00005 LEAVE SICK"), job.runAndRead());
        assertEquals(List.of(row(1001, 20260414, "L", "SICK", "X", 5, 20261231)), atsent());
    }

    /** ATTSND-R07, L58: with X nothing more is sent, however often the job runs. */
    @Test
    public void aCancellationIsSentOnce() {
        job.sent(1001, 20260414, "L", "SICK", "S", 1, OLD);
        job.run();
        job.evening(2027, 1, 1);
        assertEquals(0, job.run().messagesSent());
        assertEquals(1, job.queue.size());
        assertEquals(List.of(row(1001, 20260414, "L", "SICK", "X", 2, 20261231)), atsent());
    }

    /** ATTSND-R05, L34 and L40: new again, also with the same content, and after 2 comes 3. */
    @Test
    public void aCancelledDayThatIsEnteredAgainIsNewAndItsNumberGoesOn() {
        job.day(1001, 20260414, "L", "SICK").sent(1001, 20260414, "L", "SICK", "X", 2, OLD)
                .day(1002, 20260414, "W", "HOME").sent(1002, 20260414, "L", "SICK", "X", 8, OLD);
        assertEquals(List.of("Process 0001001-20260414-00003 LEAVE SICK", "Process 0001002-20260414-00009 WFH HOME"),
                job.runAndRead());
        assertEquals(List.of(row(1001, 20260414, "L", "SICK", "S", 3, 20261231),
                row(1002, 20260414, "W", "HOME", "S", 9, 20261231)), atsent());
    }

    /** ATTSND-R07: any status but capital S counts as not sent. In ATDAY it goes out as new; without a day never. */
    @Test
    public void anOddStatusCountsAsNotSent() {
        job.day(1, 20260401, "L", "A").sent(1, 20260401, "L", "A", "", 5, OLD)
                .day(2, 20260401, "L", "A").sent(2, 20260401, "L", "A", "s", 6, OLD)
                .sent(3, 20260401, "L", "A", "", 7, OLD).sent(4, 20260401, "L", "A", "?", 8, OLD);
        assertEquals(List.of("Process 0000001-20260401-00006 LEAVE A", "Process 0000002-20260401-00007 LEAVE A"),
                job.runAndRead());
        assertEquals(List.of(row(1, 20260401, "L", "A", "S", 6, 20261231), row(2, 20260401, "L", "A", "S", 7, 20261231),
                row(3, 20260401, "L", "A", "", 7, OLD), row(4, 20260401, "L", "A", "?", 8, OLD)), atsent());
    }

    /** ATTSND-R08: what happened in between is not sent, only what is different at the time of the run. */
    @Test
    public void onlyTheSituationOfTheMomentCounts() {
        job.day(1, 20260401, "L", "A").day(2, 20260401, "L", "A").day(3, 20260401, "L", "A").day(4, 20260401, "L", "A");
        job.run();
        // Entered and deleted again; changed and changed back; changed twice; deleted and entered again, twice.
        job.day(9, 20260401, "L", "A").store.delete(9, 20260401);
        job.day(1, 20260401, "W", "B").day(1, 20260401, "L", "A");
        job.day(2, 20260401, "W", "B").day(2, 20260401, "W", "C");
        job.store.delete(3, 20260401);
        job.day(3, 20260401, "L", "A").store.delete(4, 20260401);
        job.day(4, 20260401, "W", "D");
        assertEquals(List.of("Change 0000002-20260401-00002 WFH C", "Change 0000004-20260401-00002 WFH D"),
                job.runAndRead());
    }

    /**
     * ATTSND-R10, L24 and L55: Process and Change mixed by person and date, then the cancellations by person and date.
     * Keys are numbers: 9 comes before 10, and 20260402 before 20260410.
     */
    @Test
    public void newAndChangedDaysComeFirstThenCancellations() {
        job.sent(10, 20260401, "L", "", "S", 1, OLD).sent(9, 20260410, "L", "", "S", 1, OLD)
                .sent(9, 20260402, "L", "", "S", 1, OLD).sent(9, 20260405, "W", "", "S", 1, OLD)
                .day(10, 20260403, "W", "").day(9, 20260405, "L", "").day(10, 20260402, "L", "")
                .day(9, 20260411, "L", "").day(9, 20260403, "L", "");
        assertEquals(List.of("Process 0000009-20260403-00001 LEAVE ", "Change 0000009-20260405-00002 LEAVE ",
                "Process 0000009-20260411-00001 LEAVE ", "Process 0000010-20260402-00001 LEAVE ",
                "Process 0000010-20260403-00001 WFH ", "Cancel 0000009-20260402-00002 LEAVE ",
                "Cancel 0000009-20260410-00002 LEAVE ", "Cancel 0000010-20260401-00002 LEAVE "), job.runAndRead());
    }

    /**
     * ATTSND-R09: the job has reached 1005. A new day of 1008 still goes tonight, one of 1002 tomorrow; the unchanged
     * day of 1001 that is deleted now is still cancelled tonight, and 1005 itself gets a second message.
     */
    @Test
    public void whatUsersSaveDuringTheRunGoesWithThisRunOrTheNext() {
        job.day(1001, 20260414, "L", "").sent(1001, 20260414, "L", "", "S", 1, OLD).day(1005, 20260414, "L", "");
        job.afterSending = text -> {
            if (text.contains("0001005-20260414-00001")) {
                job.day(1008, 20260414, "W", "").day(1002, 20260414, "W", "");
                job.store.delete(1001, 20260414);
                job.store.delete(1005, 20260414);
            }
        };
        assertEquals(List.of("Process 0001005-20260414-00001 LEAVE ", "Process 0001008-20260414-00001 WFH ",
                "Cancel 0001001-20260414-00002 LEAVE ", "Cancel 0001005-20260414-00002 LEAVE "), job.runAndRead());
        assertEquals(List.of("Process 0001002-20260414-00001 WFH "), job.runAndRead());
        assertEquals(HrSystem.expected(job.store.allDays()), HrSystem.replay(job.queue.stream()
                .filter(text -> !text.contains("0001001-")).toList()));
    }

    /**
     * ATTSND-R11 (b): not sent and not counted, ATSENT unchanged, and named by person and date in every run. Only
     * capital L and W are known; a blank type is not.
     */
    @Test
    public void aDayOfAnotherTypeIsNamedAndNotSent() {
        job.day(5, 20260402, "l", "").day(5, 20260401, "w", "").day(3, 20260401, "", "").day(4, 20260401, "X", "")
                .day(6, 20260401, "L", "");
        for (int run = 0; run < 2; run++) {
            SendResult result = job.run();
            assertEquals(run == 0 ? 1 : 0, result.messagesSent());
            assertEquals(List.of(new DayKey(3, 20260401), new DayKey(4, 20260401), new DayKey(5, 20260401),
                    new DayKey(5, 20260402)), result.daysNotSent());
        }
        assertEquals(List.of(row(6, 20260401, "L", "", "S", 1, 20261231)), atsent());
    }

    /** ATTSND-R11 (b): HR keeps the old type until it is corrected; the day is still there, so it is not cancelled. */
    @Test
    public void aSentDayThatGetsAnotherTypeStaysWithHrAsItWas() {
        job.day(1, 20260401, "l", "NEW").sent(1, 20260401, "L", "A", "S", 1, OLD)
                .day(2, 20260401, "l", "A").sent(2, 20260401, "L", "A", "X", 2, OLD);
        SendResult result = job.run();
        assertEquals(new SendResult(0, List.of(new DayKey(1, 20260401), new DayKey(2, 20260401))), result);
        assertEquals(List.of(row(1, 20260401, "L", "A", "S", 1, OLD), row(2, 20260401, "L", "A", "X", 2, OLD)),
                atsent());
        job.day(1, 20260401, "W", "NEW").day(2, 20260401, "L", "A");
        assertEquals(List.of("Change 0000001-20260401-00002 WFH NEW", "Process 0000002-20260401-00003 LEAVE A"),
                job.runAndRead());
    }

    /** ATTSND-R11: the RPG sent type l as WFH. Unchanged it is still named; deleted it is cancelled as WFH, L80. */
    @Test
    public void aDayThatTheRpgSentWithAnotherTypeIsCancelledAsWfh() {
        job.day(1, 20260401, "l", "A").sent(1, 20260401, "l", "A", "S", 1, OLD);
        assertEquals(new SendResult(0, List.of(new DayKey(1, 20260401))), job.run());
        job.store.delete(1, 20260401);
        assertEquals(List.of("Cancel 0000001-20260401-00002 WFH A"), job.runAndRead());
        assertEquals(List.of(row(1, 20260401, "l", "A", "X", 2, 20261231)), atsent());
    }

    /** ATTSND-R12, ATTSND-R13, L73: 99998 + 1 is 99999, and 99999 + 1 loses its first digit. */
    @Test
    public void afterNumber99999ComesZero() {
        job.day(1, 20260401, "W", "").sent(1, 20260401, "L", "", "S", 99998, OLD)
                .day(2, 20260401, "W", "").sent(2, 20260401, "L", "", "S", 99999, OLD)
                .sent(3, 20260401, "L", "", "S", 99999, OLD);
        assertEquals(List.of("Change 0000001-20260401-99999 WFH ", "Change 0000002-20260401-00000 WFH ",
                "Cancel 0000003-20260401-00000 LEAVE "), job.runAndRead());
        assertEquals(List.of(99999, 0, 0), atsent().stream().map(SentDay::messageCount).toList());
    }

    /** ATTSND-R13, L74: 100,002 messages in one run. All are sent, and the count of the run says 2. */
    @Test
    public void theCountOfTheRunStartsAgainAfter99999() {
        IntStream.rangeClosed(1, 100_002).forEach(employee -> job.day(employee, 20260401, "L", ""));
        assertEquals(2, job.run().messagesSent());
        assertEquals(100_002, job.queue.size());
        assertEquals("0100002-20260401-00001", HrMessageReader.read(job.queue.get(100_001)).number());
    }

    /** ATTSND-R15, L75: only the row of a message gets the job date; the old order 12302026 of the others stays. */
    @Test
    public void theDateLastSentIsWrittenAsYearMonthDayAndOldValuesStay() {
        job.jobDate = LocalDate.of(2027, 1, 2);
        job.day(1, 20260401, "L", "").day(2, 20260401, "L", "").sent(2, 20260401, "L", "", "S", 1, OLD)
                .day(3, 20260401, "W", "").sent(3, 20260401, "L", "", "S", 1, OLD)
                .sent(4, 20260401, "L", "", "S", 1, OLD).sent(5, 20260401, "L", "", "X", 2, 99999999);
        job.run();
        assertEquals(List.of(20270102, OLD, 20270102, 20270102, 99999999),
                atsent().stream().map(SentDay::lastSent).toList());
    }

    /** ATTSND-R17 (b), ATTSND-R15: ATSENT has the reason as entered, so the day is not sent again the next evening. */
    @Test
    public void aReasonWithSignsIsStoredAsEntered() {
        job.day(1, 20260401, "L", "R&D <DAY>");
        job.run();
        assertEquals("R&D <DAY>", atsent().get(0).reason());
        assertEquals(0, job.run().messagesSent());
        assertEquals(List.of(new AttendanceDay(1, 20260401, "L", "R&D <DAY>")), job.store.allDays());
    }

    /** ATTSND-R24, ATTSND-R25: every run counts from zero, and a second run right away sends nothing. */
    @Test
    public void runningAgainRightAwaySendsNothing() {
        job.day(1, 20260401, "L", "").day(2, 20260401, "W", "").sent(3, 20260401, "L", "", "S", 1, OLD);
        assertEquals(new SendResult(3, List.of()), job.run());
        List<SentDay> after = atsent();
        assertEquals(new SendResult(0, List.of()), job.run());
        assertEquals(after, atsent());
        assertEquals(3, job.queue.size());
    }

    /** ATTSND-R24: with nothing in the tables the run is normal and the count is 0. */
    @Test
    public void emptyTablesAreNoError() {
        assertEquals(new SendResult(0, List.of()), job.run());
    }

    /** ATTSND-R23: a run that starts while another one is sending gets nothing done, and the first goes on. */
    @Test
    public void aSecondRunEndsWithoutSending() {
        job.day(1, 20260401, "L", "").day(2, 20260401, "L", "");
        Job second = new Job(job.store);
        job.afterSending = text -> assertEquals(Optional.empty(), second.tryRun(job.store));
        assertEquals(2, job.run().messagesSent());
        assertEquals(List.of(), second.queue);
        assertEquals("afterwards it can run", 0, second.run().messagesSent());
    }

    /** ATTSND-R23: a run that breaks off does not keep the next one out. */
    @Test
    public void afterABreakTheNextRunCanStart() {
        job.day(1, 20260401, "L", "");
        job.afterSending = text -> {
            throw new IllegalStateException("stop");
        };
        assertThrows(IllegalStateException.class, job::run);
        job.afterSending = text -> { };
        assertTrue(job.tryRun(job.store).isPresent());
    }
}
