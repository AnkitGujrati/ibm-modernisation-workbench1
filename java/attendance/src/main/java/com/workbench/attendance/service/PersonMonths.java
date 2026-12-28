package com.workbench.attendance.service;

import com.workbench.attendance.model.Person;
import java.util.List;

/** The months screen of the inquiry: every month in use for one person. */
public record PersonMonths(Person person, List<MonthLine> lines) {
    public PersonMonths {
        lines = List.copyOf(lines);
    }
}
