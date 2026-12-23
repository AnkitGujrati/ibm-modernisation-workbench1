# Payroll: scope

## Purpose
Once a week an operator enters a week number; approved time cards become gross pay, tax and net pay, a printed register and three ledger postings. The set also lets a user change an employee's department, hourly rate and status.

## Business flow
1. Employees exist in EMPMAST and time cards in TIMECARD. **The repository does not show how either gets there** (gaps 1 and 2).
2. EMPMNT changes existing employees.
3. PAYCALC reads all time cards, takes those of the requested week with status `A`, writes PAYHIST and sets the card to `P`. If the employee is missing or not active, it sets the card to `E` and writes no pay.
4. PAYREG prints the PAYHIST rows of the week with totals and calls GLPOST three times: 600000 gross (debit), 230000 tax (credit), 100000 net (credit).
5. GLPOST writes GLTRAN. That is the last output of this set; GLSUM (ledger set) reads GLTRAN afterwards.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| EMPMNT | set | Changes department, hourly rate and status of an employee; refuses a raise above 20 percent |
| PAYCALC | set | Calculates weekly pay and tax from approved time cards |
| PAYREG | set | Prints the payroll register of a week and posts the totals to the ledger |
| AUDLOGR | shared helper | Writes one audit record; called by EMPMNT when the rate changes |
| GLPOST | shared helper | Writes one ledger transaction; called by PAYREG |

## Tables
| Table | Key | Used by this set | Filled by |
| --- | --- | --- | --- |
| EMPMAST | EMEMPN, unique | Read by all three programs, updated by EMPMNT | Unknown, no program inserts (gap 1) |
| TIMECARD | TCWEEK + TCEMPN, unique | Read and updated by PAYCALC | Unknown, no program inserts (gap 2) |
| PAYHIST | none | Written by PAYCALC, read by PAYREG | PAYCALC |
| GLACCT | GAACCT, unique | Read by GLPOST | Unknown, no program inserts (gap 3) |
| GLTRAN | none | Written by GLPOST | GLPOST |
| AUDITLOG | none | Written by AUDLOGR | AUDLOGR; CUSTMNT also writes it directly |

TAXTBL is not part of this set: it holds sales tax. The payroll tax bands are constants in PAYCALC (lines 43 to 48).

## Screens and reports
| Object | Type | Used by | Formats |
| --- | --- | --- | --- |
| EMPMNTD | Screen | EMPMNT | EMPPMT (ask for the employee), EMPDTL (change) |
| PAYRPT | Report | PAYREG | REGHDR, REGLIN, REGTOT |
| MENUD | Screen of MAINMNU, outside the set | - | MENU; field MNUM supplies the week |

## How each program starts
| Program | Started by |
| --- | --- |
| EMPMNT | Menu option 4 (MAINMNU line 52) |
| PAYCALC | Menu option 10, with the week from MNUM (MAINMNU line 69) |
| PAYREG | Menu option 10, straight after PAYCALC, same week (MAINMNU line 70) |
| AUDLOGR | EMPMNT line 55 |
| GLPOST | PAYREG lines 36, 39 and 42 |

MAINMNU is started by CL program STRORDAPP. No command, scheduled job, NITEJOB step or MTHEND step starts a payroll program. "Weekly" is therefore a manual habit, not a schedule.

## Gaps
Missing sources
1. **New employees.** No program inserts EMPMAST rows. EMPMNT also cannot change the name, type (`S`/`H`) or yearly salary, although PAYCALC depends on type and salary. Find out: which system or person maintains them.
2. **Time cards.** No program inserts TIMECARD rows or sets status `A`. Find out: where they come from, who approves them, and what status `N` stands for (the DDS lists only the codes `N A P E`).
3. **Ledger accounts.** No program inserts GLACCT rows and the repository has no data. Find out: whether 600000, 230000 and 100000 exist and are active. If not, GLPOST silently posts to 999999.

Missing steps
4. **Rejected cards.** Nothing reports cards set to `E`, and no program sets them back. Find out: who notices and corrects them.
5. **Paying people.** No bank file, payslip or payment program exists; only the ledger entry does. Find out: how net pay reaches employees.
6. **Tax payable.** No other program uses account 230000. Find out: how the tax is paid over and cleared.
7. **Raises above 20 percent.** The EMPMNT comment says personnel enter them, but no program or user check for this exists. Find out: how they are entered today.

Behaviour that needs a decision
8. **Running a week twice.** PAYCALC skips cards already at `P`, but PAYREG has no "already posted" check, so choosing option 10 again for the same week posts the whole week's totals again. Late cards added to a week have the same effect. Find out: whether reruns happen and how they are corrected.
9. **Week number.** Neither MAINMNU nor PAYCALC checks it. MNUM has 7 digits and is shared with the order number; the week has 6. Find out: which weeks are valid.

Not in the repository
10. No authority settings, sample data or operating instructions, so it does not show who may run payroll or change pay rates.

## Build order
Called programs first, as the analyzer gives it:

1. AUDLOGR
2. GLPOST
3. PAYCALC
4. EMPMNT (calls AUDLOGR)
5. PAYREG (calls GLPOST)

- The set calls no program of another set.
- PAYCALC and PAYREG do not call each other, but PAYREG needs the PAYHIST rows that PAYCALC writes. Build and test them as a pair.
- The RPG calls are external program calls, so this order matters for Java and its tests; the RPG programs only need their files to exist when they are compiled.

## Shared tables
"Outside" means programs that are not in this set and are not its helpers. Writers outside the repository are unknown (gaps 1 to 3).

| Table | Outside this set | What must hold while RPG and Java both run |
| --- | --- | --- |
| EMPMAST | No program found | EMPMNT keeps the employee record locked while the change screen is open (chain line 26, screen line 37, update line 53). PAYCALC and PAYREG only read. If EMPMNT runs in RPG and Java at once, both must lock, or check that the row is unchanged, before updating. |
| TIMECARD | No program found | PAYCALC reads every card of every week for update, so it briefly locks cards that it does not change. Only one version of PAYCALC may run. Keep the codes `N A P E`. |
| PAYHIST | No program found | No unique key, so nothing stops a second row for the same employee and week. Java PAYREG must see all rows of PAYCALC before it starts. |
| GLACCT | Read by GLTRIAL (ledger) | Read only here. Keep the meaning of status `A`, and account 999999 for unknown or closed accounts. |
| GLTRAN | Read by GLSUM (ledger). Also written through GLPOST by the five programs under Shared helpers | Same row layout and sign (debit positive), source `PAY`, reference = week. GTDATE must stay a number in yyyymmdd form, because GLSUM divides it by 100 to get the period (GLSUM line 14). |
| AUDITLOG | Written directly by CUSTMNT, and through AUDLOGR by ARDUNN, CUSTMNT and ORDCNL | Same row layout and action `PAYRATE`. ALCUST holds an employee number here but a customer number in the other programs, so only the action tells them apart. No program reads the table. |

- **Number ranges:** none. The set does not call GETNUM or use NUMCTL; the ledger reference is the week number.
- **Posting date:** GLPOST uses `*DATE`, the job date, while AUDLOGR uses `%date()`, the current date. They can differ in a job that runs past midnight. The posting date, not the payroll week, decides the month in which GLSUM counts the pay.
- **To verify on the IBM i:** GLPOST and AUDLOGR return without setting LR, so their files stay open between calls. Rows written to GLTRAN and AUDITLOG may be buffered and reach the table late. Check this before comparing RPG and Java output while a job is still running.

## Shared helpers
Java needs its own version of both helpers. The RPG copies stay until every caller below has moved, and until then a change to one copy must also be made in the other.

| Helper | RPG programs that still need it | Sets |
| --- | --- | --- |
| AUDLOGR | ARDUNN, CUSTMNT, ORDCNL | customers, orders |
| GLPOST | APMTCH, APPAY, PORCV, ARPAYP, ORDINV | purchasing, customers, orders |

EMPMNT, PAYCALC and PAYREG have no caller except MAINMNU, so nothing else in the repository needs their RPG versions after cut-over.

## Transactions
No program of this set or its helpers uses commit or rollback. The groups that belong together are:

| Group | Tables | What a failure halfway leaves today |
| --- | --- | --- |
| PAYCALC, one time card (write line 57, update line 24) | PAYHIST, TIMECARD | A PAYHIST row while the card is still `A`: the next run pays that card twice. Or, if output is buffered (to verify on the IBM i), a card marked `P` without its PAYHIST row: never paid. This is the program the analyzer lists as writing several tables without commit. |
| PAYREG, one week (calls on lines 36, 39 and 42) | GLTRAN, three rows through GLPOST | One or two of the three postings, so the ledger does not balance. Running PAYREG again posts all three once more. If output is buffered (to verify on the IBM i), some or all postings can be lost although the register was printed. |
| EMPMNT, one rate change (update line 53, call line 55) | EMPMAST, AUDITLOG through AUDLOGR | A changed pay rate without an audit record. |

- **PAYCALC and PAYREG together** are not one transaction. If PAYREG fails, the cards are already `P`, and the only menu route back is option 10 again.
- **For Java:** each row of the table is one `UnitOfWork`. Whether a whole PAYCALC run should be one transaction is a decision for a person.
- **Journaling:** database transactions need the tables to be journaled. SOURCE-INVENTORY.md names only ITEMMAST, so check EMPMAST, TIMECARD, PAYHIST, GLTRAN and AUDITLOG.

## Cut-over
MAINMNU is the only driver that calls this set. NITEJOB, MTHEND, the CL programs and the commands need no change.

| Remove or redirect in MAINMNU | Lines | Prototype |
| --- | --- | --- |
| Option 4, EMPMNT | 51 to 52 | 10 |
| Option 10, PAYCALC then PAYREG | 67 to 70 | 21 to 23 and 24 to 26 |

- **PAYCALC and PAYREG switch together**, on the same day and between two payroll weeks. Never run a week in both RPG and Java on the live tables, because the ledger postings would be doubled.
- **EMPMNT** can switch separately, because it shares only EMPMAST with the other two. Take the RPG option away at the same moment.
- If the calls are removed, also remove the texts for options 4 and 10 from screen MENUD. Field MNUM stays, because option 5 uses it. Variable `week` (line 35) is then unused.
- The repository does not show how a user would start the Java version from the menu. That needs a decision.
- **Before the switch:** no card of an earlier week should still be waiting at `A`, and every week already calculated should be posted once. No program reports either, so it needs a query.
- **After the switch:** GLSUM must still find the Java postings in GLTRAN. Check this at the first month-end, which runs on day 1 at 04:00.
