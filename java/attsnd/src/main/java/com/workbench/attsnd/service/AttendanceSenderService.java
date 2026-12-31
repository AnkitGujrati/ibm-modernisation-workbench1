package com.workbench.attsnd.service;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.FiveDigitCounter;
import com.workbench.attsnd.model.NumericDate;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.queue.MessageQueue;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.SentDayRepository;
import com.workbench.attsnd.repository.UnitOfWork;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * ATTSND-R21, changed: a message is noted before it is sent. Each message goes through three steps, and the run can
 * break off between any two of them:
 * <ol>
 * <li>The row of ATSENT and the message are saved together in one unit of work. Before that, nothing has happened and
 *     the next run compares the day again.
 * <li>The message is put on the queue. If this did not happen, the next run sends the message as it was noted.
 * <li>The message is marked as sent. If this did not happen, the next run sends exactly the same message once more.
 * </ol>
 */
public class AttendanceSenderService implements AttendanceSender {
    private final AttendanceDayRepository days;
    private final SentDayRepository sentDays;
    private final OutboxRepository outbox;
    private final UnitOfWork unitOfWork;
    private final MessageQueue queue;
    private final RunGuard runGuard;
    private final Supplier<LocalDateTime> clock;

    /**
     * @param unitOfWork covers sentDays and outbox
     * @param clock gives the local time, asked again for every message (ATTSND-R14)
     */
    public AttendanceSenderService(AttendanceDayRepository days, SentDayRepository sentDays, OutboxRepository outbox,
            UnitOfWork unitOfWork, MessageQueue queue, RunGuard runGuard, Supplier<LocalDateTime> clock) {
        this.days = days;
        this.sentDays = sentDays;
        this.outbox = outbox;
        this.unitOfWork = unitOfWork;
        this.queue = queue;
        this.runGuard = runGuard;
        this.clock = clock;
    }

    @Override
    public Optional<SendResult> run(LocalDate jobDate) {
        return runGuard.runAlone(() -> new Run(NumericDate.of(jobDate)).execute());
    }

    /** One run with its own job date and counts. ATTSND-R24: every run counts from zero. */
    private final class Run {
        private final int jobDate;
        private final List<DayKey> daysNotSent = new ArrayList<>();
        private int messagesSent;

        Run(int jobDate) {
            this.jobDate = jobDate;
        }

        /** ATTSND-R10: new and changed days first, then the cancellations, each by person and date. */
        SendResult execute() {
            sendMessagesOfBrokenRun();
            sendNewAndChangedDays();
            sendCancellations();
            return new SendResult(messagesSent, daysNotSent);
        }

        /** ATTSND-R21, changed: before any day is compared, in the order in which they were noted, and unchanged. */
        private void sendMessagesOfBrokenRun() {
            outbox.findUnsent().forEach(this::send);
        }

        /**
         * ATTSND-R01: every day in the table, whatever its date or person. ATTSND-R08: only as it is at this moment.
         *
         * <p>ATTSND-R09: each day is read when its turn comes, so the run sees what users save meanwhile further on.
         */
        private void sendNewAndChangedDays() {
            Optional<AttendanceDay> next = days.findNext(DayKey.START);
            while (next.isPresent()) {
                AttendanceDay day = next.get();
                if (day.hasKnownType()) {
                    unitOfWork.execute(() -> noteNewOrChangedDay(day)).ifPresent(this::send);
                } else {
                    // ATTSND-R11, changed: named in every run until the type is corrected. ATSENT stays as it is.
                    daysNotSent.add(day.key());
                }
                next = days.findNext(day.key());
            }
        }

        private Optional<OutboxMessage> noteNewOrChangedDay(AttendanceDay day) {
            Optional<SentDay> row = sentDays.findForUpdate(day.key());
            SentDay before = row.orElseGet(() -> SentDay.neverSent(day.key()));
            if (before.isSent() && before.hasContentOf(day)) {
                return Optional.empty(); // ATTSND-R03
            }
            // ATTSND-R04: a change if HR has the day.
            // ATTSND-R02, ATTSND-R05: new if HR never had it or it was cancelled.
            Verb verb = before.isSent() ? Verb.CHANGE : Verb.PROCESS;
            SentDay after = before.sentAs(day, jobDate);
            if (row.isPresent()) {
                sentDays.update(after);
            } else {
                sentDays.insert(after);
            }
            return Optional.of(noteMessage(verb, after));
        }

        private void sendCancellations() {
            Optional<SentDay> next = sentDays.findNext(DayKey.START);
            while (next.isPresent()) {
                DayKey key = next.get().key();
                unitOfWork.execute(() -> noteCancellation(key)).ifPresent(this::send);
                next = sentDays.findNext(key);
            }
        }

        /**
         * ATTSND-R06: only if the day is no longer in ATDAY; a day with an unknown type is still there.
         *
         * <p>ATTSND-R07: only if HR has the day, so each cancellation is sent once.
         */
        private Optional<OutboxMessage> noteCancellation(DayKey key) {
            return sentDays.findForUpdate(key)
                    .filter(SentDay::isSent)
                    .filter(sent -> days.find(key).isEmpty())
                    .map(sent -> {
                        SentDay after = sent.cancelled(jobDate);
                        sentDays.update(after);
                        return noteMessage(Verb.CANCEL, after);
                    });
        }

        private OutboxMessage noteMessage(Verb verb, SentDay day) {
            return outbox.add(day, HrMessage.text(verb, day, clock.get()));
        }

        /** ATTSND-R20: sent means put on the queue. ATTSND-R24: a message of a broken run counts as well. */
        private void send(OutboxMessage message) {
            queue.send(message.text());
            unitOfWork.execute(() -> outbox.markSent(message, clock.get()));
            messagesSent = FiveDigitCounter.next(messagesSent);
        }
    }
}
