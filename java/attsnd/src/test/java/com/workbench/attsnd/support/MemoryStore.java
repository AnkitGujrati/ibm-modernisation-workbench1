package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.DayKey;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.SentDayRepository;
import com.workbench.attsnd.repository.UnitOfWork;
import com.workbench.attsnd.repository.memory.InMemoryAttendanceDayRepository;
import com.workbench.attsnd.repository.memory.InMemoryOutboxRepository;
import com.workbench.attsnd.repository.memory.InMemorySentDayRepository;
import com.workbench.attsnd.repository.memory.InMemoryUnitOfWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public class MemoryStore implements Store {
    private final InMemoryUnitOfWork unitOfWork = new InMemoryUnitOfWork();
    private final InMemoryAttendanceDayRepository days = new InMemoryAttendanceDayRepository(unitOfWork);
    private final InMemorySentDayRepository sentDays = new InMemorySentDayRepository(unitOfWork);
    private final InMemoryOutboxRepository outbox = new InMemoryOutboxRepository(unitOfWork);
    private boolean running;

    private final RunGuard runGuard = new RunGuard() {
        @Override public <T> Optional<T> runAlone(Supplier<T> run) {
            if (running) {
                return Optional.empty();
            }
            running = true;
            try {
                return Optional.of(run.get());
            } finally {
                running = false;
            }
        }
    };

    @Override public AttendanceDayRepository days() { return days; }

    @Override public SentDayRepository sentDays() { return sentDays; }

    @Override public OutboxRepository outbox() { return outbox; }

    @Override public UnitOfWork unitOfWork() { return unitOfWork; }

    @Override public RunGuard runGuard() { return runGuard; }

    @Override public void enter(AttendanceDay day) {
        if (days.find(day.key()).isPresent()) {
            days.update(day);
        } else {
            days.add(day);
        }
    }

    @Override public void delete(int employee, int date) { days.delete(new DayKey(employee, date)); }

    @Override public void add(SentDay day) { sentDays.insert(day); }

    @Override public List<AttendanceDay> allDays() {
        List<AttendanceDay> all = new ArrayList<>();
        Optional<AttendanceDay> next = days.findNext(DayKey.START);
        while (next.isPresent()) {
            all.add(next.get());
            next = days.findNext(next.get().key());
        }
        return all;
    }

    @Override public List<SentDay> allSentDays() { return sentDays.all(); }

    @Override public List<OutboxMessage> allMessages() { return outbox.all(); }

    @Override public void close() { }
}
