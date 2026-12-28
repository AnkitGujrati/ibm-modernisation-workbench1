package com.workbench.payroll.support;

import com.workbench.payroll.service.EmployeeChange;
import com.workbench.payroll.service.EmployeeDetails;
import com.workbench.payroll.service.EmployeeMaintenanceScreens;
import com.workbench.payroll.service.EmployeeSelection;
import com.workbench.payroll.service.ScreenKey;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/** Plays a user of EMPMNT: gives prepared answers and remembers what was shown. */
public class ScriptedScreens implements EmployeeMaintenanceScreens {
    public final List<String> messages = new ArrayList<>();
    public final List<EmployeeDetails> shown = new ArrayList<>();
    private final Deque<EmployeeSelection> selections = new ArrayDeque<>();
    private final Deque<EmployeeChange> changes = new ArrayDeque<>();

    public ScriptedScreens employee(int number) {
        selections.add(new EmployeeSelection(ScreenKey.ENTER, number));
        return this;
    }

    public ScriptedScreens f3() {
        selections.add(new EmployeeSelection(ScreenKey.EXIT, 0));
        return this;
    }

    /** @param typed the number typed before F12, which a CA key does not send */
    public ScriptedScreens f12(int typed) {
        selections.add(new EmployeeSelection(ScreenKey.CANCEL, typed));
        return this;
    }

    public ScriptedScreens answer(EmployeeChange change) {
        changes.add(change);
        return this;
    }

    public boolean finished() {
        return selections.isEmpty() && changes.isEmpty();
    }

    @Override
    public EmployeeSelection askEmployee(String message) {
        messages.add(message);
        return selections.remove();
    }

    @Override
    public EmployeeChange askChange(EmployeeDetails current) {
        shown.add(current);
        return changes.remove();
    }
}
