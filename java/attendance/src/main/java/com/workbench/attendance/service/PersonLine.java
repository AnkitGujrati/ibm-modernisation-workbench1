package com.workbench.attendance.service;

import com.workbench.attendance.model.DayCount;
import com.workbench.attendance.model.Person;

/** One person with the days of all requested months. */
public record PersonLine(Person person, DayCount days) {
}
