package com.workbench.payroll.repository;

import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.model.TimeCardKey;
import java.util.Optional;

/** TIMECARD, read one card at a time in key order. Each card read is reserved until the running unit of work ends. */
public interface TimeCardRepository {
    Optional<TimeCard> firstForUpdate();

    Optional<TimeCard> nextForUpdate(TimeCardKey previous);

    void update(TimeCard card);
}
