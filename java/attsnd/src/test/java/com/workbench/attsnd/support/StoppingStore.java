package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.queue.MessageQueue;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.SentDayRepository;
import com.workbench.attsnd.repository.UnitOfWork;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/** Tables and queue that break off the run at one point of the message about one employee. */
public class StoppingStore implements Store {
    /** The error that stands for the end of the job. */
    public static class Stopped extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }

    /** Every point of ATTSND-R21, in order. The first three are inside the first transaction. */
    public enum Stop {
        BEFORE_ATSENT, AFTER_ATSENT, AFTER_NOTING_THE_MESSAGE, BEFORE_THE_QUEUE, AFTER_THE_QUEUE, WHILE_MARKING,
        AFTER_THE_MARK;

        /** The ATSENT row and the message were committed before the stop. */
        public boolean isSaved() {
            return compareTo(BEFORE_THE_QUEUE) >= 0;
        }

        public boolean isOnQueue() {
            return compareTo(AFTER_THE_QUEUE) >= 0;
        }

        public boolean isMarked() {
            return this == AFTER_THE_MARK;
        }
    }

    private final Store real;
    private final Stop stop;
    private final int employee;
    private boolean marked;

    public StoppingStore(Store real, Stop stop, int employee) {
        this.real = real;
        this.stop = stop;
        this.employee = employee;
    }

    private void at(Stop here, int changedEmployee) {
        if (stop == here && employee == changedEmployee) {
            throw new Stopped();
        }
    }

    public MessageQueue queue(List<String> to) {
        return text -> {
            int about = Integer.parseInt(HrMessageReader.read(text).employee());
            at(Stop.BEFORE_THE_QUEUE, about);
            to.add(text);
            at(Stop.AFTER_THE_QUEUE, about);
        };
    }

    @Override public SentDayRepository sentDays() {
        SentDayRepository table = real.sentDays();
        return new SentDayRepository() {
            @Override public Optional<SentDay> findNext(DayKey previous) { return table.findNext(previous); }

            @Override public Optional<SentDay> findForUpdate(DayKey key) { return table.findForUpdate(key); }

            @Override public void insert(SentDay day) { change(day, () -> table.insert(day)); }

            @Override public void update(SentDay day) { change(day, () -> table.update(day)); }

            private void change(SentDay day, Runnable write) {
                at(Stop.BEFORE_ATSENT, day.employeeNumber());
                write.run();
                at(Stop.AFTER_ATSENT, day.employeeNumber());
            }
        };
    }

    @Override public OutboxRepository outbox() {
        OutboxRepository table = real.outbox();
        return new OutboxRepository() {
            @Override public OutboxMessage add(SentDay day, String text) {
                OutboxMessage message = table.add(day, text);
                at(Stop.AFTER_NOTING_THE_MESSAGE, day.employeeNumber());
                return message;
            }

            @Override public List<OutboxMessage> findUnsent() { return table.findUnsent(); }

            @Override public void markSent(OutboxMessage message, LocalDateTime moment) {
                table.markSent(message, moment);
                at(Stop.WHILE_MARKING, message.employeeNumber());
                marked = message.employeeNumber() == employee;
            }
        };
    }

    @Override public UnitOfWork unitOfWork() {
        UnitOfWork transaction = real.unitOfWork();
        return new UnitOfWork() {
            @Override public <T> T execute(Supplier<T> work) {
                T result = transaction.execute(work);
                if (marked) {
                    at(Stop.AFTER_THE_MARK, employee);
                }
                return result;
            }
        };
    }

    @Override public AttendanceDayRepository days() { return real.days(); }

    @Override public RunGuard runGuard() { return real.runGuard(); }

    @Override public void enter(AttendanceDay day) { real.enter(day); }

    @Override public void delete(int employeeNumber, int date) { real.delete(employeeNumber, date); }

    @Override public void add(SentDay day) { real.add(day); }

    @Override public List<AttendanceDay> allDays() { return real.allDays(); }

    @Override public List<SentDay> allSentDays() { return real.allSentDays(); }

    @Override public List<OutboxMessage> allMessages() { return real.allMessages(); }

    @Override public void close() { real.close(); }
}
