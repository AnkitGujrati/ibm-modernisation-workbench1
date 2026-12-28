package com.workbench.attendance.repository;

import com.workbench.attendance.model.Person;
import java.util.List;
import java.util.Optional;

/** ATEMP, the attendance list. This set only reads it. */
public interface PersonRepository {
    Optional<Person> find(int number);

    /** Returns everyone, in number order. */
    List<Person> findAll();
}
