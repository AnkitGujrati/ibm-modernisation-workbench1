package com.workbench.payroll.repository.memory;

import com.workbench.payroll.model.Employee;
import com.workbench.payroll.repository.EmployeeRepository;
import java.util.List;
import java.util.Optional;

public class InMemoryEmployeeRepository implements EmployeeRepository {
    private final KeyedTable<Integer, Employee> table;

    public InMemoryEmployeeRepository(InMemoryUnitOfWork unitOfWork) {
        table = new KeyedTable<>("EMPMAST", Employee::number, unitOfWork);
    }

    public void add(Employee employee) {
        table.add(employee);
    }

    @Override
    public Optional<Employee> find(int number) {
        return table.find(number);
    }

    /** Memory has one user, so there is nothing to reserve. */
    @Override
    public Optional<Employee> findForUpdate(int number) {
        return table.find(number);
    }

    @Override
    public void update(Employee employee) {
        table.update(employee);
    }

    public List<Employee> all() {
        return table.all();
    }
}
