package com.workbench.attendance.model;

/** A row of ATEMP. */
public record Person(int number, String name, String department) {
    public Person {
        number = FieldLimits.number(number, 7, "AEEMPN");
        name = FieldLimits.text(name, 30, "AENAME");
        department = FieldLimits.text(department, 3, "AEDEPT");
    }
}
