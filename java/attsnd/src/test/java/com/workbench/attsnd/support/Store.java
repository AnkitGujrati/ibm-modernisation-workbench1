package com.workbench.attsnd.support;

import com.workbench.attsnd.model.AttendanceDay;
import com.workbench.attsnd.model.OutboxMessage;
import com.workbench.attsnd.model.SentDay;
import com.workbench.attsnd.repository.AttendanceDayRepository;
import com.workbench.attsnd.repository.OutboxRepository;
import com.workbench.attsnd.repository.RunGuard;
import com.workbench.attsnd.repository.SentDayRepository;
import com.workbench.attsnd.repository.UnitOfWork;
import java.util.List;

/** The tables of one test. What the code under test gets comes first; the rest is for the test itself. */
public interface Store extends AutoCloseable {
    AttendanceDayRepository days();

    SentDayRepository sentDays();

    OutboxRepository outbox();

    UnitOfWork unitOfWork();

    RunGuard runGuard();

    /** What the entry screen does: writes the day, or replaces it. */
    void enter(AttendanceDay day);

    /** What the entry screen does with type D. */
    void delete(int employee, int date);

    void add(SentDay day);

    /** ATDAY, by person and date. */
    List<AttendanceDay> allDays();

    /** ATSENT, by person and date. */
    List<SentDay> allSentDays();

    /** ATOUT, in the order of AOSEQ. */
    List<OutboxMessage> allMessages();

    @Override
    void close();
}
