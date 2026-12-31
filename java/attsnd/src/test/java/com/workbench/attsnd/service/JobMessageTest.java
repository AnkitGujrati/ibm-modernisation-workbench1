package com.workbench.attsnd.service;

import static org.junit.Assert.assertEquals;

import com.workbench.attsnd.model.DayKey;
import java.util.List;
import org.junit.Test;

/** ATTSND-R24 (changed): ATTSNDC lines 8 and 9, 'Messages sent to HR:' *BCAT and five digits, then the days not sent. */
public class JobMessageTest {
    @Test
    public void theNumberHasFiveDigits() {
        assertEquals(List.of("Messages sent to HR: 00000"), JobMessage.lines(new SendResult(0, List.of())));
        assertEquals(List.of("Messages sent to HR: 00012"), JobMessage.lines(new SendResult(12, List.of())));
        assertEquals(List.of("Messages sent to HR: 99999"), JobMessage.lines(new SendResult(99999, List.of())));
    }

    /** The decision asks for the employee and the date; the wording is that of the Java. */
    @Test
    public void eachDayThatWasNotSentIsNamed() {
        assertEquals(List.of("Messages sent to HR: 00003",
                "Not sent, the type is not L or W: employee 1002, date 20260415",
                "Not sent, the type is not L or W: employee 9999999, date 00000000"),
                JobMessage.lines(new SendResult(3, List.of(new DayKey(1002, 20260415), new DayKey(9999999, 0)))));
    }

    /** ATTSND-R23: the text for a run on the database does not claim that it was another run. */
    @Test
    public void aLockInUseIsReported() {
        assertEquals("ATRUN is in use, probably by another run: nothing was sent to HR", JobMessage.ATRUN_IS_IN_USE);
    }
}
