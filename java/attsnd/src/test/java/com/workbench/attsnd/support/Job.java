package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.queue.MessageQueue;
import com.workbench.attsnd.service.AttendanceSenderService;
import com.workbench.attsnd.service.SendResult;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** The job of one evening after the other, with a queue that keeps every message. */
public class Job {
    public final Store store;
    /** Everything that was ever put on the queue, in order. */
    public final List<String> queue = new ArrayList<>();
    public LocalDate jobDate = LocalDate.of(2026, 12, 31);
    public LocalDateTime now = LocalDateTime.of(2026, 12, 31, 20, 0, 5);
    /** Called with each message after it is on the queue; this is where a test lets things happen during a run. */
    public Consumer<String> afterSending = text -> { };

    public Job(Store store) {
        this.store = store;
    }

    public Job day(int employee, int date, String type, String reason) {
        store.enter(new AttendanceDay(employee, date, type, reason));
        return this;
    }

    public Job sent(int employee, int date, String type, String reason, String status, int count, int last) {
        store.add(new SentDay(employee, date, type, reason, status, count, last));
        return this;
    }

    /** Goes to 20:00:05 of another day. */
    public void evening(int year, int month, int day) {
        jobDate = LocalDate.of(year, month, day);
        now = jobDate.atTime(20, 0, 5);
    }

    public SendResult run() {
        return tryRun(store).orElseThrow(() -> new AssertionError("another run is active"));
    }

    /** A run on tables that may be wrapped, for example to make it stop. */
    public Optional<SendResult> tryRun(Store tables) {
        MessageQueue sending = text -> {
            queue.add(text);
            afterSending.accept(text);
        };
        return tryRun(tables, sending);
    }

    public Optional<SendResult> tryRun(Store tables, MessageQueue sending) {
        return new AttendanceSenderService(tables.days(), tables.sentDays(), tables.outbox(), tables.unitOfWork(),
                sending, tables.runGuard(), () -> now).run(jobDate);
    }

    /** Runs and returns the complete text of the only message. */
    public String messageText() {
        run();
        if (queue.size() != 1) {
            throw new AssertionError("expected one message, not " + queue);
        }
        return queue.get(0);
    }

    /** Runs and returns only the messages of this run, each in short, see {@link HrMessageReader#brief()}. */
    public List<String> runAndRead() {
        int before = queue.size();
        run();
        return HrMessageReader.brief(queue.subList(before, queue.size()));
    }
}
