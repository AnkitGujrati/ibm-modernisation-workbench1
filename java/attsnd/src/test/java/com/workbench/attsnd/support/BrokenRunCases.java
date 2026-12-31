package com.workbench.attsnd.support;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.service.SendResult;
import com.workbench.attsnd.support.StoppingStore.Stop;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * ATTSND-R21 (b): a run stops at every point, something happens to the day or not, and the next run goes on. The same
 * cases run in memory and on H2.
 *
 * <p>Messages are written in short: P, H or X for new, change or cancellation, the number, and the content. A is leave
 * FAMILY, B is work from home HOME, C is leave SICK. "P1A X2A" is: new, number 1, with A; then cancelled, number 2.
 */
public final class BrokenRunCases {
    private static final int EMPLOYEE = 1005;
    private static final int DATE = 20260414;

    /** What had to be sent when the run stopped. */
    public enum Start {
        /** Never sent, and A in ATDAY. */
        NEW("", "A", "P1A"),
        /** HR has A, and B in ATDAY. */
        CHANGED("P1A", "B", "H2B"),
        /** HR has A, and no row in ATDAY. */
        CANCELLED("P1A", "", "X2A"),
        /** HR had A and it was cancelled; B in ATDAY. */
        ENTERED_AGAIN("P1A X2A", "B", "P3B");

        final String hrHeard;
        final String day;
        final String message;

        Start(String hrHeard, String day, String message) {
            this.hrHeard = hrHeard;
            this.day = day;
            this.message = message;
        }
    }

    /**
     * What happens to the day before the next run, worked out by hand from ATTSND L27 to L68.
     *
     * @param day the content in ATDAY at the next run, empty if there is no row
     * @param ifNotSaved what the next run sends when nothing was saved: it compares with ATSENT as it was
     * @param afterSaved what follows the message when it was saved: ATSENT already has its content and number
     */
    private record Next(Start start, String title, String day, String ifNotSaved, String afterSaved) { }

    private static final List<Next> NEXT = List.of(
            new Next(Start.NEW, "unchanged", "A", "P1A", ""),
            new Next(Start.NEW, "changed", "C", "P1C", "H2C"),
            new Next(Start.NEW, "deleted", "", "", "X2A"),
            new Next(Start.NEW, "deleted and entered again", "A", "P1A", ""),
            new Next(Start.CHANGED, "unchanged", "B", "H2B", ""),
            new Next(Start.CHANGED, "changed again", "C", "H2C", "H3C"),
            new Next(Start.CHANGED, "changed back", "A", "", "H3A"),
            new Next(Start.CHANGED, "deleted", "", "X2A", "X3B"),
            new Next(Start.CHANGED, "deleted and entered again", "B", "H2B", ""),
            new Next(Start.CANCELLED, "still deleted", "", "X2A", ""),
            new Next(Start.CANCELLED, "entered again", "A", "", "P3A"),
            new Next(Start.CANCELLED, "entered again with other content", "C", "H2C", "P3C"),
            new Next(Start.ENTERED_AGAIN, "unchanged", "B", "P3B", ""),
            new Next(Start.ENTERED_AGAIN, "changed", "C", "P3C", "H4C"),
            new Next(Start.ENTERED_AGAIN, "deleted", "", "", "X4B"),
            new Next(Start.ENTERED_AGAIN, "deleted and entered again", "B", "P3B", ""));

    private BrokenRunCases() {
    }

    /** One stop, then a complete run. Returns the number of cases. */
    public static int oneStop(Start start, Supplier<Store> tables) {
        int cases = 0;
        for (Next next : NEXT) {
            if (next.start == start) {
                for (Stop stop : Stop.values()) {
                    try (Store store = tables.get()) {
                        Case test = new Case(store, start, start + ", stop " + stop + ", then " + next.title);
                        test.runUntil(stop);
                        test.happens(next);
                        test.finish(next, stop.isSaved(), copies(stop) + (stop.isMarked() ? 0 : 1));
                        cases++;
                    }
                }
            }
        }
        return cases;
    }

    /** The run that sends the message left by a broken run stops as well, and a third run is complete. */
    public static int stopWhileResending(Start start, Supplier<Store> tables) {
        int cases = 0;
        for (Next next : NEXT) {
            if (next.start == start) {
                for (Stop first : List.of(Stop.BEFORE_THE_QUEUE, Stop.AFTER_THE_QUEUE, Stop.WHILE_MARKING)) {
                    for (Stop second : List.of(Stop.BEFORE_THE_QUEUE, Stop.AFTER_THE_QUEUE, Stop.WHILE_MARKING,
                            Stop.AFTER_THE_MARK)) {
                        for (boolean early : new boolean[] {true, false}) {
                            try (Store store = tables.get()) {
                                Case test = new Case(store, start, start + ", stop " + first + ", " + next.title
                                        + (early ? " before" : " after") + " a second stop " + second);
                                test.runUntil(first);
                                if (early) {
                                    test.happens(next);
                                }
                                test.runUntil(second);
                                if (!early) {
                                    test.happens(next);
                                }
                                test.finish(next, true,
                                        copies(first) + copies(second) + (second.isMarked() ? 0 : 1));
                                cases++;
                            }
                        }
                    }
                }
            }
        }
        return cases;
    }

    private static int copies(Stop stop) {
        return stop.isOnQueue() ? 1 : 0;
    }

    private static AttendanceDay content(String letter) {
        return switch (letter) {
            case "A" -> new AttendanceDay(EMPLOYEE, DATE, "L", "FAMILY");
            case "B" -> new AttendanceDay(EMPLOYEE, DATE, "W", "HOME");
            case "C" -> new AttendanceDay(EMPLOYEE, DATE, "L", "SICK");
            default -> throw new IllegalArgumentException(letter);
        };
    }

    private static final class Case {
        private final Job job;
        private final Start start;
        private final String title;
        private int evening = 1;

        Case(Store store, Start start, String title) {
            this.start = start;
            this.title = title;
            job = new Job(store);
            evening();
            // What HR heard before comes from complete runs, so that the queue can be replayed from the beginning.
            if (!start.hrHeard.isEmpty()) {
                store.enter(content("A"));
                job.run();
                evening();
            }
            if (start == Start.ENTERED_AGAIN) {
                store.delete(EMPLOYEE, DATE);
                job.run();
                evening();
            }
            change(start.day);
            // Somebody before and somebody after this employee, both new.
            job.day(1001, DATE, "W", "BEFORE").day(1009, DATE, "W", "AFTER");
            assertEquals(title, start.hrHeard, heard(EMPLOYEE));
        }

        private void evening() {
            job.evening(2027, 1, evening++);
        }

        private void change(String letter) {
            boolean exists = job.store.allDays().stream().anyMatch(d -> d.employeeNumber() == EMPLOYEE);
            if (exists) {
                job.store.delete(EMPLOYEE, DATE);
            }
            if (!letter.isEmpty()) {
                job.store.enter(content(letter));
            }
        }

        void runUntil(Stop stop) {
            StoppingStore stopping = new StoppingStore(job.store, stop, EMPLOYEE);
            assertThrows(title, StoppingStore.Stopped.class,
                    () -> job.tryRun(stopping, stopping.queue(job.queue)));
            evening();
        }

        void happens(Next next) {
            change(next.day);
        }

        void finish(Next next, boolean saved, int copies) {
            int before = job.queue.size();
            SendResult result = job.run();
            assertEquals(title + ": count of the run", job.queue.size() - before, result.messagesSent());
            List<String> expected = new ArrayList<>(List.of(start.hrHeard));
            if (saved) {
                for (int i = 0; i < copies; i++) {
                    expected.add(start.message);
                }
                expected.add(next.afterSaved);
            } else {
                expected.add(next.ifNotSaved);
            }
            expected.removeIf(String::isEmpty);
            assertEquals(title, String.join(" ", expected), heard(EMPLOYEE));
            assertEquals(title + ": the person before, once", "P1?", heard(1001));
            assertEquals(title + ": the person after, once", "P1?", heard(1009));
            assertEquals(title + ": HR has what ATDAY has", HrSystem.expected(job.store.allDays()),
                    HrSystem.replay(job.queue));
            assertTrue(title, job.store.allMessages().stream().allMatch(OutboxMessage::isSent));
            evening();
            assertEquals(title + ": nothing left", 0, job.run().messagesSent());
        }

        /** What HR heard about one employee, in short. */
        private String heard(int employee) {
            List<String> all = new ArrayList<>();
            for (String text : job.queue) {
                HrMessageReader m = HrMessageReader.read(text);
                if (Integer.parseInt(m.employee()) == employee) {
                    String kind = switch (m.kind()) {
                        case "Process" -> "P";
                        case "Change" -> "H";
                        case "Cancel" -> "X";
                        default -> "?" + m.kind();
                    };
                    String reason = switch (m.type() + " " + m.reason()) {
                        case "LEAVE FAMILY" -> "A";
                        case "WFH HOME" -> "B";
                        case "LEAVE SICK" -> "C";
                        default -> "?";
                    };
                    all.add(kind + Integer.parseInt(m.number().substring(17)) + reason);
                }
            }
            return String.join(" ", all);
        }
    }
}
