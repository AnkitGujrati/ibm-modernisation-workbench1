package com.workbench.payroll.service;

/**
 * Puts the register on paper, on a screen or in a file.
 *
 * <p>PAYREG-R03 is NOT COMPLETE: nothing prints pages yet. The RPG prints the headings at the start and again before
 * a detail line when the page is full, with the job date and the page number. The report only supplies that date. An
 * implementation for paper must still add the headings, the page numbers and the page overflow.
 */
public interface PayRegisterPrinter {
    void print(PayRegisterReport report);
}
