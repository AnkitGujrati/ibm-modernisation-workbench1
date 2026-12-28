package com.workbench.attendance.repository.memory;

import com.workbench.attendance.model.Person;
import com.workbench.attendance.repository.PersonRepository;
import java.util.List;
import java.util.Optional;

public class InMemoryPersonRepository implements PersonRepository {
    private final KeyedTable<Integer, Person> table;

    public InMemoryPersonRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("ATEMP", Person::number, unitOfWork);
    }

    public void add(Person person) {
        table.add(person);
    }

    @Override
    public Optional<Person> find(int number) {
        return table.find(number);
    }

    @Override
    public List<Person> findAll() {
        return table.all();
    }
}
