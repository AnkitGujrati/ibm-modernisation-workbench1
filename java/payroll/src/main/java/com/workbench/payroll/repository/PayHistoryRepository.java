package com.workbench.payroll.repository;

import com.workbench.payroll.model.PayRecord;
import java.util.List;

/** PAYHIST, the pay history. It has no key, so an employee can have several rows for one week. */
public interface PayHistoryRepository {
    void add(PayRecord payRecord);

    /** Returns the rows of the week in the order in which they were added. */
    List<PayRecord> findByWeek(int week);
}
