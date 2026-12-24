package com.workbench.payroll.support;

import com.workbench.payroll.model.LedgerTransaction;
import com.workbench.payroll.model.TimeCard;
import com.workbench.payroll.model.TimeCardKey;
import com.workbench.payroll.repository.LedgerTransactionRepository;
import com.workbench.payroll.repository.TimeCardRepository;
import java.util.Optional;

/** The error that a test makes happen between two updates. */
public class InjectedFailure extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public enum Moment { BEFORE_THE_WRITE, AFTER_THE_WRITE }

    /** Time cards whose update fails for one employee. */
    public static TimeCardRepository onCardOf(int employee, Moment moment, TimeCardRepository real) {
        return new TimeCardRepository() {
            @Override public Optional<TimeCard> firstForUpdate() { return real.firstForUpdate(); }

            @Override public Optional<TimeCard> nextForUpdate(TimeCardKey previous) {
                return real.nextForUpdate(previous);
            }

            @Override public void update(TimeCard card) {
                if (card.employeeNumber() != employee) {
                    real.update(card);
                    return;
                }
                if (moment == Moment.AFTER_THE_WRITE) {
                    real.update(card);
                }
                throw new InjectedFailure();
            }
        };
    }

    /** A ledger in which posting number n (1, 2, 3) fails. */
    public static LedgerTransactionRepository onPosting(int n, Moment moment, LedgerTransactionRepository real) {
        return new LedgerTransactionRepository() {
            private int count;

            @Override public void add(LedgerTransaction transaction) {
                boolean fails = ++count == n;
                if (!fails || moment == Moment.AFTER_THE_WRITE) {
                    real.add(transaction);
                }
                if (fails) {
                    throw new InjectedFailure();
                }
            }
        };
    }
}
