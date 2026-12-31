# Customer listing: scope

## Purpose
A menu user prints a list of all customers by sales region, with number, name, region, status and open balance. Each region gets a subtotal, and one total comes at the end. Customers without a region get no subtotal of their own (gap 2).

## Business flow
1. Customers exist in CUSTMAST. **The repository does not show how they get there** (gap 1).
2. Other programs change them: CUSTBAL adds invoices and subtracts payments (CMBAL, line 8), CUSTMNT changes name, credit limit and status (lines 101 to 105), ARDUNN puts customers on hold (lines 31 to 33). All are outside this flow.
3. The user picks menu option 6. CUSTLST has no parameters, so it always lists every customer, whatever the status.
4. CUSTLST reads all customers through CUSTML1, in order of region and customer number. It prints the customers, a subtotal for each region that is not blank, and the total. The report is the last output; the flow writes no table.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| CUSTLST | set | Prints the customer listing with region subtotals and a total; no parameters |

The flow uses no helper and calls no other program.

## Tables
| Table | Key | Used by this flow | Filled by |
| --- | --- | --- | --- |
| CUSTMAST | CMCUST, unique | Read by CUSTLST through CUSTML1 | Unknown, no program inserts (gap 1); updated by CUSTBAL, CUSTMNT and ARDUNN |
| CUSTML1 | CMREGN, CMCUST | Logical file over CUSTMAST, no select or omit | - |

## Screens and reports
| Object | Type | Used by | Formats |
| --- | --- | --- | --- |
| CUSRPT | Report | CUSTLST | CUSHDR (headings), CUSLIN (customer), CUSRGN (region total), CUSTOT (total) |
| MENUD | Screen of MAINMNU, outside the flow | - | MENU |

## How each program starts
| Program | Started by |
| --- | --- |
| CUSTLST | Menu option 6 (MAINMNU lines 59 to 60) |

MAINMNU is started by CL program STRORDAPP. No CL program, command, scheduled job, NITEJOB step or MTHEND step starts CUSTLST.

## Gaps
Missing sources
1. **Customers and their region.** No program inserts CUSTMAST rows, and none changes the region (CMREGN); CUSTMNT does not show it. Find out: which system or person creates customers and sets the region, and whether the region can be blank (see gap 2).

Behaviour that needs a decision
2. **Customers without a region get no subtotal of their own.** Blank is also the start value of SAVRGN (line 4), so line 13 sees no change of region and FIRST stays `Y`. Their balances are then added to the subtotal of the next region. If every customer has a blank region, no subtotal is printed and the total is .00. Find out: whether such customers exist, and whether Java must repeat or correct this (question on CUSTLST-R08; R09 follows it).
3. **Held and closed customers count in the totals.** There is no test on status, so `H` and `C` are listed and added too. Find out: whether this is intended (question on CUSTLST-R01), and whether the total is compared with receivables account 120000.
4. **A total that is too large loses its first digits.** A region total or final total above 99,999,999,999.99 prints without them (lines 25 and 39). Find out: whether Java must repeat this or show the full amount (question on CUSTLST-R12).

Not in the repository
5. **Users of the report.** No sample output, authority settings or operating instructions. Find out: who uses the list and how often.
6. **Print and text settings.** The page length, overflow line, date order, printer or paper size, and the character set (CCSID) of CUSTMAST are not shown. Until the real values are known, Java uses 66 lines, overflow at line 60, month-day-year, and the text order of code page 37.

Kept as the RPG does it, no decision needed
- **An empty table prints a total without headings.** The headings are printed only before a customer line (lines 20 to 23), so an empty CUSTMAST gives one line with .00 (CUSTLST-R16).

## Build order
1. CUSTLST

It calls no program and no helper, so nothing has to be built before it.

## Shared tables
CUSTMAST, read through CUSTML1, is the only table. The flow only reads it, so no lock, number range or code is written from Java.

| Program outside the flow | Use of CUSTMAST | Lines |
| --- | --- | --- |
| CUSTBAL (called by ORDINV in the nightly batch, and by ARPAYP at month end) | Updates: adds to CMBAL, negative for payments | 6 to 9 |
| CUSTMNT (menu option 2) | Updates: name, credit limit, status, change date | 32, 101 to 105 |
| ARDUNN (nightly batch) | Updates: CMSTAT from `A` to `H` | 26 to 33 |
| CRDCHKR, CUSTINQ, CUSTSTM, ORDIMP, ORDINQ, ORDINV, ORDPRC, PRCCALC | Read only | 12, 36, 17, 62, 30, 16, 29, 28 |
| CUSTAGE, SLSSUM | Read only, SQL join | 24, 30 |

While RPG and Java both run:
- **Locking:** Java must read without `FOR UPDATE`. CUSTMNT locks the customer (line 32) and keeps the lock while screen DETAIL waits for the user. Whether the Java read then waits depends on the isolation level of its connection, so test this. The RPG opens CUSTML1 for input only, without commitment control (no COMMIT keyword on line 2), and takes no row locks.
- **Timing:** the RPG reads row by row, without a snapshot. A list printed while ORDINV or ARPAYP runs can mix old and new balances. Compare RPG and Java only while no updating program runs: the nightly batch starts Monday to Friday at 22:00, month end on day 1 at 04:00.
- **Order:** sort by CMREGN, then CMCUST, the key of CUSTML1. The assumed text order is EBCDIC code page 37: blank, most signs, lower case, upper case, digits, with a few signs such as ~ { } and \ among the letters. The repository does not show the CCSID (gap 6). Java and H2 normally put digits before letters and upper case before lower case. If regions mix these, the regions come out in another order, so Java must set the order itself.
- **Codes:** the table text names `A`, `H` and `C`. CUSTLST prints the code and never tests it. No program changes CMREGN; ORDINV also uses it for the tax (line 20) and SLSSUM for the sales summary (line 34).

## Shared helpers
None. No RPG helper copy has to stay because of this flow.

## Transactions
None in this flow: CUSTLST updates no table and uses no commit or rollback. The analyzer lists no program of the flow that writes several tables without commit.

Outside the flow, these update CUSTMAST together with other tables, without commit:
- ORDINV: ARINV, ORDHDR, the balance (through CUSTBAL) and the ledger (through GLPOST), lines 38 to 59.
- ARPAYP: ARINV, the balance, the ledger and CASHRCPT, lines 30 to 41.
- ARDUNN and CUSTMNT: the customer and AUDITLOG; ARDUNN also ARINV.

A failure halfway in ORDINV or ARPAYP can leave a CMBAL that does not agree with the invoices or the ledger, and this list would show it. That is not for this flow to repair.

## Cut-over
MAINMNU is the only caller in the repository.

| Remove or redirect in MAINMNU | Lines | Also affected |
| --- | --- | --- |
| Option 6, CUSTLST | 59 to 60 | Prototype 11; text on screen MENUD line 14 |

- NITEJOB, MTHEND, the CL programs and the commands need no change.
- CUSTMAST and CUSTML1 stay. Only CUSTLST uses CUSTML1 in this repository; whether anything else uses it is not shown.
- RPG and Java can run side by side, because neither changes data. Going back only means restoring option 6.
- The Java prints the page itself, with headings, columns and page breaks. This replaces "Layout comes later" of `migration/target.md` for this flow.
- **Not decided:** how a user starts the Java version, and how its page reaches a printer. Keep option 6 until this is settled.
- **Before the switch:** compare lines, region order, subtotals, total and page breaks on the same data, including customers without a region (gap 2). The page length, overflow line and date order in use are not in the repository (gap 6); Java needs the same values.
