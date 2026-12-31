package com.workbench.attendance.repository;

import com.workbench.attendance.model.Person;
import java.util.List;
import java.util.Optional;

/** ATEMP, the people whose days are recorded. This application only reads it. */
public interface PersonRepository {
    Optional<Person> find(int number);

    /** Everybody, in order of number. */
    List<Person> findAll();
}
