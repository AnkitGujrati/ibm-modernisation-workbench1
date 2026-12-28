package com.workbench.payroll.service;

/** Prints the payroll register of a week and posts its totals to the ledger. Replaces RPG program PAYREG. */
public interface PayRegister {
    /**
     * Posts the full totals on every call, also when the week was posted before.
     *
     * @param week the week, as yyyyww; only its length is checked
     */
    PayRegisterReport run(int week);
}
