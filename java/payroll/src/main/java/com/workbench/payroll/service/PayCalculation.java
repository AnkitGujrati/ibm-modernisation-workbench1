package com.workbench.payroll.service;

/** Turns the approved time cards of a week into pay records. Replaces RPG program PAYCALC. */
public interface PayCalculation {
    /**
     * Each card is saved on its own. If one fails, that card is undone, the run stops with the error and the cards
     * before it stay saved.
     *
     * @param week the week to pay, as yyyyww; only its length is checked
     */
    void run(int week);
}
