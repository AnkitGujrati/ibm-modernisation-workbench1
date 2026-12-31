# Vendor listing: scope

## Purpose
A menu user prints a list of vendors with number, name, status and amount owed, and one total at the end. Only active vendors (status `A`) are listed, unless the program is asked for all.

## Business flow
1. Vendors exist in VENDMAST. **The repository does not show how they get there** (gap 1).
2. APMTCH adds matched invoices to the amount owed (VMBAL, line 65) and APPAY subtracts payments (line 43). Both are outside this flow.
3. The user picks menu option 7. MAINMNU passes `N`, so only status `A` is listed.
4. VNDLST reads the whole table in vendor number order, prints the selected vendors and the total. The report is the last output; the flow writes no table.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| VNDLST | set | Prints the vendor listing; parameter PALL, 1 character: `Y` lists every status |

The flow uses no helper and calls no other program.

## Tables
| Table | Key | Used by this flow | Filled by |
| --- | --- | --- | --- |
| VENDMAST | VMVEND, unique | Read by VNDLST | Unknown, no program inserts (gap 1); VMBAL updated by APMTCH and APPAY |

## Screens and reports
| Object | Type | Used by | Formats |
| --- | --- | --- | --- |
| VNDRPT | Report | VNDLST | VNDHDR (headings), VNDLIN (vendor), VNDTOT (total) |
| MENUD | Screen of MAINMNU, outside the flow | - | MENU; it has no field for "all vendors" |

## How each program starts
| Program | Started by |
| --- | --- |
| VNDLST | Menu option 7 (MAINMNU line 62), always with `N` (line 32) |

MAINMNU is started by CL program STRORDAPP. No CL program, command, scheduled job, NITEJOB step or MTHEND step starts VNDLST.

## Gaps
Missing sources
1. **Vendors.** No program inserts VENDMAST rows, and none changes the name or status. Find out: which system or person maintains vendors and puts them on hold.

Behaviour that needs a decision
2. **"All vendors" cannot be reached.** Nothing in the repository passes `Y`: MAINMNU never changes `showAll`. Find out: whether anyone calls VNDLST another way with `Y`, and whether Java must offer it.
3. **Vendors on hold are left out of the total.** From the menu, "Total owed" covers active vendors only, and the report does not say so. Find out: whether readers know this, and whether the total is compared with payables account 200000.

Not in the repository
4. **Users of the report.** No sample output, print settings, authority settings or operating instructions. Find out: who uses the list, how often, and on which printer or paper size.


## Build order
1. VNDLST

It calls no program and no helper, so nothing has to be built before it.

## Shared tables
VENDMAST is the only table. The flow only reads it, so no lock, number range or code is written from Java.

| Program outside the flow | Use of VENDMAST | Lines |
| --- | --- | --- |
| APMTCH (called by MTHEND) | Updates: adds to VMBAL | 65 to 66 |
| APPAY (called by APPAYC, Friday 18:00) | Updates: subtracts from VMBAL, only if VMSTAT is `A` | 39 to 44 |
| ITMMNT, POCRT, POLATE | Read only | 70, 30, 14 |

While RPG and Java both run:
- **Locking:** Java must read without `FOR UPDATE`. Whether the read can still wait for, or hold up, APMTCH or APPAY depends on the isolation level of the Java connection. The RPG reads without commitment control (no COMMIT keyword on VNDLST line 2) and takes no row locks.
- **Timing:** the RPG reads row by row, without a snapshot. A list printed while APMTCH or APPAY runs can mix old and new balances. Compare RPG and Java only while neither runs.
- **Codes:** `A` is active; the table text also names `H`. Any status other than `A` is left out. APPAY and POCRT also test for `A`, so its meaning must not change.
- **Order:** sort by VMVEND, the table key.

## Shared helpers
None. No RPG helper copy has to stay because of this flow.

## Transactions
None in this flow: VNDLST updates no table and uses no commit or rollback. The analyzer lists no program of the flow that writes several tables without commit.

Outside the flow, APPAY and APMTCH each update VENDMAST, APINV and, through GLPOST, the ledger without commit. A failure halfway can leave a VMBAL that does not agree with the ledger, and this list would show it. That is not for this flow to repair.

## Cut-over
MAINMNU is the only caller in the repository.

| Remove or redirect in MAINMNU | Lines | Also affected |
| --- | --- | --- |
| Option 7, VNDLST | 61 to 62 | Prototype 14 to 16; variable `showAll` (32) is then unused; text on screen MENUD line 15 |

- NITEJOB, MTHEND, the CL programs and the commands need no change.
- RPG and Java can run side by side, because neither changes data. Going back only means restoring option 7.
- **Not decided:** how a user starts the Java version, and who prints the report. The Java makes the printed page as text (the person kept rules R04 and R08 to R11, which replaces "Layout comes later" of `migration/target.md` for this flow). Keep option 7 until this is settled.
- **Before the switch:** compare lines, order and total on the same data, with `N` and, if it is kept, with `Y` (gap 2).
