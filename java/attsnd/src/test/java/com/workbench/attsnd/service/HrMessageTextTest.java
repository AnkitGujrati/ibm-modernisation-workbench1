package com.workbench.attsnd.service;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import com.workbench.attsnd.support.HrMessageReader;
import com.workbench.attsnd.support.Job;
import com.workbench.attsnd.support.MemoryStore;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.Test;

/** The complete text of the messages, written by hand from ATTSND L72 to L115 and the approved changes. */
public class HrMessageTextTest {
    private final Job job = new Job(new MemoryStore());

    private static String reasonOf(String reason) {
        String text = new Job(new MemoryStore()).day(1001, 20260414, "L", reason).messageText();
        return text.substring(text.indexOf("<Reason>") + 8, text.lastIndexOf("</Reason>"));
    }

    /** ATTSND-R12, R14, R16, R18, R26: the example of scope.md, with the date in the right order. */
    @Test
    public void aNewDayInFull() {
        job.day(1001, 20260414, "W", "Work from home");
        assertEquals("<ProcessAttendance><ApplicationArea><Sender>ATTAPP</Sender>"
                + "<CreationDateTime>2026-12-31T20:00:05</CreationDateTime><BODID>0001001-20260414-00001</BODID>"
                + "</ApplicationArea><DataArea><Process/><Attendance><EmployeeID>0001001</EmployeeID>"
                + "<Date>2026-04-14</Date><Type>WFH</Type><Reason>Work from home</Reason></Attendance></DataArea>"
                + "</ProcessAttendance>", job.messageText());
    }

    /** ATTSND L38, L42, L43: the verb is Change in all three places, with the new type and reason; 12 + 1 = 13. */
    @Test
    public void aChangeInFull() {
        job.day(1234567, 20261009, "L", "SICK").sent(1234567, 20261009, "W", "Work from home", "S", 12, 12302026);
        assertEquals("<ChangeAttendance><ApplicationArea><Sender>ATTAPP</Sender>"
                + "<CreationDateTime>2026-12-31T20:00:05</CreationDateTime><BODID>1234567-20261009-00013</BODID>"
                + "</ApplicationArea><DataArea><Change/><Attendance><EmployeeID>1234567</EmployeeID>"
                + "<Date>2026-10-09</Date><Type>LEAVE</Type><Reason>SICK</Reason></Attendance></DataArea>"
                + "</ChangeAttendance>", job.messageText());
    }

    /** ATTSND L61: type and reason come from ATSENT, because the day is gone; the reason is escaped here as well. */
    @Test
    public void aCancellationInFull() {
        job.sent(7, 20270101, "L", "R&D DAY", "S", 1, 12302026);
        assertEquals("<CancelAttendance><ApplicationArea><Sender>ATTAPP</Sender>"
                + "<CreationDateTime>2026-12-31T20:00:05</CreationDateTime><BODID>0000007-20270101-00002</BODID>"
                + "</ApplicationArea><DataArea><Cancel/><Attendance><EmployeeID>0000007</EmployeeID>"
                + "<Date>2027-01-01</Date><Type>LEAVE</Type><Reason>R&amp;D DAY</Reason></Attendance></DataArea>"
                + "</CancelAttendance>", job.messageText());
    }

    /** ATTSND-R17 (b): & first, so that the & of &lt; is not written twice; quotes have no meaning here. */
    @Test
    public void signsAreWrittenTheWayXmlRequires() {
        assertEquals("R&amp;D DAY", reasonOf("R&D DAY"));
        assertEquals("a &lt;b&gt; c", reasonOf("a <b> c"));
        assertEquals("]]&gt;&amp;&amp;", reasonOf("]]>&&"));
        assertEquals("it's \"fine\"", reasonOf("it's \"fine\""));
    }

    /** ATTSND-R17 (b): a reason that looks escaped already is ordinary text, and HR reads it as it was entered. */
    @Test
    public void aReasonThatLooksEscapedIsEscapedLikeAnyOther() {
        assertEquals("A &amp;lt; B &amp;amp; C", reasonOf("A &lt; B &amp; C"));
    }

    /** What an XML reader makes of it is the reason as entered, for each kind of message. */
    @Test
    public void hrReadsTheReasonAsItWasEntered() {
        for (String reason : List.of("R&D <A> \"B\" 'C' ]]>", "&lt;&amp;&#38;", "a  b", "<Reason></Reason>", "")) {
            Job three = new Job(new MemoryStore()).day(1, 20260401, "L", reason).day(2, 20260401, "L", reason)
                    .sent(2, 20260401, "W", reason, "S", 1, 0).sent(3, 20260401, "L", reason, "S", 1, 0);
            three.run();
            assertEquals(List.of("Process " + reason, "Change " + reason, "Cancel " + reason), three.queue.stream()
                    .map(HrMessageReader::read).map(m -> m.kind() + " " + m.reason()).toList());
        }
    }

    /** ATTSND L106, %TRIM: blanks before and after go, blanks inside stay, and other white space is no blank. */
    @Test
    public void onlyBlanksAroundTheReasonAreRemoved() {
        assertEquals("a  b", reasonOf("  a  b  "));
        assertEquals("", reasonOf(""));
        assertEquals("", reasonOf("     "));
        assertEquals("\ta\t", reasonOf(" \ta\t "));
    }

    /**
     * ATTSND L106, ATTSND-R17: "blanks inside stay". The last character is a line end, so the blank in front of it is
     * inside the text and %TRIM keeps it. Only a value from outside the entry screen can have this.
     */
    @Test
    public void aBlankInFrontOfALineEndIsInsideTheReason() {
        assertEquals("a \n", reasonOf("a \n"));
        assertEquals("a \u0085", reasonOf("a \u0085"));
    }

    /**
     * ATTSND-R19. Without the reason: 19 + 17 for the first two tags, 23 sender, 56 creation time, 37 number, 18 + 10
     * up to DataArea, 10 for Process/, 12 Attendance, 32 employee, 23 date, 18 type LEAVE, 17 for the Reason tags,
     * 13 + 11 + 20 for the last three = 336. With 30 characters 366; with 30 times &amp;amp; 336 + 150 = 486.
     */
    @Test
    public void theLongestMessagesAreComplete() {
        String text = new Job(new MemoryStore()).day(9999999, 20261231, "L", "").messageText();
        assertEquals(336, text.length());
        text = new Job(new MemoryStore()).day(9999999, 20261231, "L", "A reason of thirty characters.").messageText();
        assertEquals(366, text.length());
        text = new Job(new MemoryStore()).day(9999999, 20261231, "L", "&".repeat(30)).messageText();
        assertEquals(486, text.length());
        assertEquals("&".repeat(30), HrMessageReader.read(text).reason());
        assertEquals("</Reason></Attendance></DataArea></ProcessAttendance>", text.substring(486 - 53));
        assertFalse(text, text.contains("\n"));
    }

    /** ATTSND-R16: the digits of the number, not checked to be a date. */
    @Test
    public void aDayThatIsNoDateIsSentAsItsDigits() {
        String text = job.day(0, 0, "L", "").messageText();
        assertEquals("0000000-00000000-00001", HrMessageReader.read(text).number());
        assertEquals("0000-00-00", HrMessageReader.read(text).date());
        text = new Job(new MemoryStore()).day(9999999, 99999999, "W", "").messageText();
        assertEquals("9999-99-99", HrMessageReader.read(text).date());
    }

    /**
     * ATTSND-R14 (b), ATTSND-R15: a run of 31 December goes past midnight. Each message has the real moment, date and
     * time together; ATSENT keeps the job date, taken once.
     */
    @Test
    public void afterMidnightTheMessageHasTheNewDateAndAtsentTheJobDate() {
        job.day(1001, 20260414, "L", "").day(1002, 20260414, "L", "").sent(1003, 20260414, "L", "", "S", 1, 0);
        job.now = LocalDateTime.of(2026, 12, 31, 23, 59, 59, 999_999_999);
        job.afterSending = text -> job.now = text.contains("0001001-")
                ? LocalDateTime.of(2027, 1, 1, 0, 0, 0) : LocalDateTime.of(2027, 1, 1, 0, 0, 1);
        job.run();
        assertEquals(List.of("2026-12-31T23:59:59", "2027-01-01T00:00:00", "2027-01-01T00:00:01"),
                job.queue.stream().map(text -> HrMessageReader.read(text).created()).toList());
        assertEquals(List.of(20261231, 20261231, 20261231),
                job.store.allSentDays().stream().map(row -> row.lastSent()).toList());
        assertEquals("the moment on which it was put on the queue",
                List.of(20270101000000L, 20270101000001L, 20270101000001L),
                job.store.allMessages().stream().map(row -> row.sentAt()).toList());
    }

    /** ATTSND-R14 (b), ATTSND-R15: a job date that is not today changes ATSENT only. Single digits get a zero. */
    @Test
    public void theJobDateIsNotTheDateOfTheMessage() {
        job.jobDate = LocalDate.of(2027, 1, 2);
        job.now = LocalDateTime.of(2027, 3, 4, 5, 6, 7);
        job.day(1001, 20260414, "L", "");
        assertEquals("2027-03-04T05:06:07", HrMessageReader.read(job.messageText()).created());
        assertEquals(20270102, job.store.allSentDays().get(0).lastSent());
    }
}
