package com.workbench.attendance.service;

import com.workbench.attendance.model.Person;

/** A person with the days counted in the chosen months. */
public record PersonDays(Person person, DayCounts days) {
}
