package com.workbench.payroll.service;

/** Puts the register on paper, on a screen or in a file. Layout and page headings belong here. */
public interface PayRegisterPrinter {
    void print(PayRegisterReport report);
}
