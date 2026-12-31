package com.workbench.attendance.service;

import com.workbench.attendance.model.Person;
import java.util.List;

/** The months of one person, also those without days. */
public record PersonMonths(Person person, List<MonthDays> months) {
    public PersonMonths {
        months = List.copyOf(months);
    }
}
