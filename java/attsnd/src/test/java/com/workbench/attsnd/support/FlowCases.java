package com.workbench.attsnd.support;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.queue.MessageQueueException;
import com.workbench.attsnd.service.SendResult;
import java.util.List;

/**
 * One evening from the first input to the last output, on any tables. ATSENT was filled by the RPG on 30 December 2026,
 * so ASLAST is 12302026 there. By hand from ATTSND:
 * <pre>
 * employee  ATDAY           ATSENT before        what happens
 * 1001      W Work from home  -                  Process, number 1
 * 1002      x Odd             -                  named, not sent
 * 1003      L Family        L Family         S 1   nothing
 * 1004      -               W Work from home S 2   Cancel, number 3, after all others
 * 1005      L R&amp;D           L R&amp;D            X 2   Process, number 3
 * 1006      l               l                S 1   named, not sent, and not cancelled
 * 1007      L SICK          W                S 99999   Change, number 0
 * </pre>
 */
public final class FlowCases {
    private static final int OLD = 12302026;

    private static final SentDay ROW_1003 = new SentDay(1003, 20260416, "L", "Family", "S", 1, OLD);
    private static final SentDay ROW_1004 = new SentDay(1004, 20260417, "W", "Work from home", "S", 2, OLD);
    private static final SentDay ROW_1006 = new SentDay(1006, 20260421, "l", "", "S", 1, OLD);
    private static final List<DayKey> NOT_SENT = List.of(new DayKey(1002, 20260415), new DayKey(1006, 20260421));

    private static final String MESSAGE_1 = text("Process", "2026-12-31", "0001001-20260414-00001", "0001001",
            "2026-04-14", "WFH", "Work from home");
    private static final String MESSAGE_2 = text("Process", "2026-12-31", "0001005-20260420-00003", "0001005",
            "2026-04-20", "LEAVE", "R&amp;D");
    private static final String MESSAGE_3 = text("Change", "2026-12-31", "0001007-20260422-00000", "0001007",
            "2026-04-22", "LEAVE", "SICK");

    private FlowCases() {
    }

    private static String message4(String made) {
        return text("Cancel", made, "0001004-20260417-00003", "0001004", "2026-04-17", "WFH", "Work from home");
    }

    /** The form of ATTSND-R18. */
    private static String text(String kind, String made, String number, String employee, String day, String type,
            String reason) {
        return "<" + kind + "Attendance><ApplicationArea><Sender>ATTAPP</Sender><CreationDateTime>" + made
                + "T20:00:05</CreationDateTime><BODID>" + number + "</BODID></ApplicationArea><DataArea><" + kind
                + "/><Attendance><EmployeeID>" + employee + "</EmployeeID><Date>" + day + "</Date><Type>" + type
                + "</Type><Reason>" + reason + "</Reason></Attendance></DataArea></" + kind + "Attendance>";
    }

    private static Job fill(Store store) {
        return new Job(store).day(1007, 20260422, "L", "SICK").day(1001, 20260414, "W", "Work from home")
                .day(1006, 20260421, "l", "").day(1005, 20260420, "L", "R&D").day(1002, 20260415, "x", "Odd")
                .day(1003, 20260416, "L", "Family")
                .sent(1007, 20260422, "W", "", "S", 99999, OLD).sent(1005, 20260420, "L", "R&D", "X", 2, OLD)
                .sent(1003, 20260416, "L", "Family", "S", 1, OLD)
                .sent(1004, 20260417, "W", "Work from home", "S", 2, OLD).sent(1006, 20260421, "l", "", "S", 1, OLD);
    }

    public static void fromTheTablesToTheQueue(Store store) {
        Job job = fill(store);
        List<AttendanceDay> days = store.allDays();
        assertEquals(new SendResult(4, NOT_SENT), job.run());
        List<String> queue = List.of(MESSAGE_1, MESSAGE_2, MESSAGE_3, message4("2026-12-31"));
        assertEquals(queue, job.queue);
        List<SentDay> after = List.of(new SentDay(1001, 20260414, "W", "Work from home", "S", 1, 20261231), ROW_1003,
                new SentDay(1004, 20260417, "W", "Work from home", "X", 3, 20261231),
                new SentDay(1005, 20260420, "L", "R&D", "S", 3, 20261231), ROW_1006,
                new SentDay(1007, 20260422, "L", "SICK", "S", 0, 20261231));
        assertEquals(after, store.allSentDays());
        long at = 20261231200005L;
        List<OutboxMessage> outbox = List.of(new OutboxMessage(1, 1001, 20260414, 1, queue.get(0), at),
                new OutboxMessage(2, 1005, 20260420, 3, queue.get(1), at),
                new OutboxMessage(3, 1007, 20260422, 0, queue.get(2), at),
                new OutboxMessage(4, 1004, 20260417, 3, queue.get(3), at));
        assertEquals(outbox, store.allMessages());
        assertEquals("ATDAY is only read", days, store.allDays());

        // ATTSND-R25: the next evening without changes.
        job.evening(2027, 1, 1);
        assertEquals(new SendResult(0, NOT_SENT), job.run());
        assertEquals(queue, job.queue);
        assertEquals(after, store.allSentDays());
        assertEquals(outbox, store.allMessages());
    }

    /** The queue refuses the third message. Everything before it is done, the rest is untouched, nothing is half done. */
    public static void stoppedHalfway(Store store) {
        Job job = fill(store);
        assertThrows(MessageQueueException.class, () -> job.tryRun(store, text -> {
            if (text.equals(MESSAGE_3)) {
                throw new MessageQueueException("queue full", null);
            }
            job.queue.add(text);
        }));
        assertEquals(List.of(MESSAGE_1, MESSAGE_2), job.queue);
        assertEquals(List.of(new SentDay(1001, 20260414, "W", "Work from home", "S", 1, 20261231), ROW_1003, ROW_1004,
                new SentDay(1005, 20260420, "L", "R&D", "S", 3, 20261231), ROW_1006,
                new SentDay(1007, 20260422, "L", "SICK", "S", 0, 20261231)), store.allSentDays());
        assertEquals(List.of(true, true, false), store.allMessages().stream().map(OutboxMessage::isSent).toList());
        assertEquals(MESSAGE_3, store.allMessages().get(2).text());

        // The next evening: message 3 as it was noted, then the cancellation, made now.
        job.evening(2027, 1, 1);
        assertEquals(new SendResult(2, NOT_SENT), job.run());
        assertEquals(List.of(MESSAGE_1, MESSAGE_2, MESSAGE_3, message4("2027-01-01")), job.queue);
        assertEquals(new SentDay(1004, 20260417, "W", "Work from home", "X", 3, 20270101),
                store.allSentDays().get(2));
        assertEquals(List.of(20261231200005L, 20261231200005L, 20270101200005L, 20270101200005L),
                store.allMessages().stream().map(OutboxMessage::sentAt).toList());
    }
}
