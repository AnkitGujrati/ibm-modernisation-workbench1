# Leave and WFH days: scope

## Purpose
A user records leave and work-from-home days per person, one record per person per working day, for April to December 2026. The set then shows or prints how many days of each kind every person took, in total and by month.

## Business flow
1. People exist in ATEMP. **No program fills it**; only the sample script `qsqlsrc/ATTDATA.sql` inserts rows (gap 1).
2. ATTENT checks the person, dates and type, then writes, changes or deletes one ATDAY record for each Monday to Friday in the date range.
3. ATTCNT counts the `L` and `W` records of one person between two months. It is the only program that reads ATDAY for the results.
4. ATTINQ shows the counts of every person on a screen, with a month list per person (option 5).
5. ATTRPT prints the same counts for every person, their months and the grand totals. The screen and the report are the last outputs; the set writes nothing for any other set.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| ATTMNU | set | Menu with three options |
| ATTENT | set | Enters, changes or deletes days for one person and a date range; skips Saturdays and Sundays |
| ATTINQ | set | Lists people with their leave and WFH counts; option 5 shows the months of one person |
| ATTCNT | set | Counts the leave and WFH days of one person between two months |
| ATTRPT | set | Prints all people, their months that have days, and totals |

The set uses no shared helper and calls no program of another set.

CL and data files of the set:

| File | What it does |
| --- | --- |
| `qclsrc/STRATT.clle` | Adds library ATTDTA to the end of the library list and calls ATTMNU |
| `qclsrc/ATTBLD.clle` | Creates the 2 tables, 3 screens, 1 report, 5 RPG programs and STRATT; an installation step, not daily work |
| `qsqlsrc/ATTDATA.sql` | Inserts made-up sample data: 10 people and 243 days (96 `L`, 147 `W`), 2026-04-01 to 2026-12-30; "run once, on empty tables" |

## Tables
| Table | Key | Used by this set | Filled by |
| --- | --- | --- | --- |
| ATEMP | AEEMPN, unique | Read by ATTENT, ATTINQ and ATTRPT | No program inserts; sample rows from ATTDATA.sql only (gap 1) |
| ATDAY | ADEMPN + ADDATE, unique | Read, written, updated and deleted by ATTENT; read by ATTCNT | ATTENT; sample rows from ATTDATA.sql |

No program outside the set uses either table, and neither has a trigger.

## Screens and reports
| Object | Type | Used by | Formats |
| --- | --- | --- | --- |
| ATTMNUD | Screen | ATTMNU | MENU |
| ATTENTD | Screen | ATTENT | ENTRY |
| ATTINQD | Screen | ATTINQ | PEOSFL, PEOCTL, PEOFTR (people); MONSFL, MONCTL, MONFTR (months) |
| ATTPRT | Report | ATTRPT | ATHDR, ATPER, ATMON, ATTOT |

## How each program starts
| Program | Started by |
| --- | --- |
| ATTMNU | CL program STRATT (line 5) |
| ATTENT | ATTMNU option 1 (line 30) |
| ATTINQ | ATTMNU option 2 (line 32) |
| ATTRPT | ATTMNU option 3 (line 34), always for 202604 to 202612 |
| ATTCNT | ATTINQ lines 80 and 121; ATTRPT lines 19 and 33 |
| STRATT | By hand, `CALL ATTDTA/STRATT` (ATTENDANCE-README.md, install step 6) |
| ATTBLD | By hand, once at installation (ATTENDANCE-README.md, install step 4) |

MAINMNU has no option for this set. No command, scheduled job, NITEJOB step or MTHEND step starts any part of it.

## Gaps
Missing sources
1. **People.** No program inserts, changes or deletes ATEMP rows; the README says to add them to the table directly. Find out: who maintains the list, and what happens to the days of someone who leaves.
2. **Two employee tables.** Payroll has its own EMPMAST, with number, name and department in the same formats as ATEMP. Nothing links or synchronises them. Find out: whether the numbers mean the same people and which table should lead.

Time limit
3. **The period is fixed in the code.** Dates outside 20260401 to 20261231 cannot be entered (ATTENT lines 13, 14 and 59), months outside 202604 to 202612 cannot be shown (ATTINQ lines 25, 26 and 47), and the report always covers that range (ATTMNU lines 18 and 19). Days in 2027 therefore cannot be recorded. ATTINQ and ATTRPT also step through months by adding 1 (ATTINQ line 127, ATTRPT line 42), which only works within one year. Find out: what period the Java version must cover, and whether 2027 is already needed.

Missing steps
4. **Approval and allowance.** No program approves leave or holds an entitlement or balance; days count as soon as they are entered. Find out: whether either is done elsewhere.
5. **Link to payroll.** No payroll program reads ATDAY. Find out: whether leave should affect pay and how that is handled today.
6. **Reason is never shown.** ATTENT stores ADREAS (lines 90 and 98), but no program displays, prints or checks it, or lists the individual dates of a person. Find out: who needs the reason and how entries are checked.
7. **Public holidays.** The programs do not know them, so a holiday inside a range is saved as a leave or WFH day. Find out: whether this is accepted.

Behaviour that needs a decision
8. **500-person limit.** ATTINQ stops at 500 people without a message (lines 27 and 78), so its totals would then be lower than those of ATTRPT, which has no limit. Find out: how many people there can be.
9. **Replacing without warning.** Entering a day that already exists overwrites its type and reason (ATTENT lines 85 to 91). The README states this as a rule. Find out: whether users want a warning or a history.

Not in the repository
10. **Proof that it has run.** Reported by the migration lead, not recorded in the repository: on 30 December 2026 all five programs compiled on PUB400 (IBM i 7.5), after nine number fields in ATTINQD.dspf were changed from type S to Y. ATTRPT with ATTCNT ran there on the sample data for 202604 to 202612: 10 people, 96 leave days, 147 WFH days, the same counts as in ATTDATA.sql. **The three screens have not been operated there**, so ATTMNU, ATTENT and ATTINQ are compiled but not proven in use. ATTENDANCE-README.md still says that nothing was compiled. The only data is made up. Find out: whether a live version with real data exists, and whether the printed report of that run can be kept here to compare the Java with.
11. **Authority.** Nothing shows who may enter or delete days, or see them. Reasons can be sensitive (the sample data has `Sick`). Find out: who may do and see what.
12. **Use of the report.** The repository does not show who receives ATTPRT, how often, or on which printer.

## Build order
Called programs first, as the analyzer gives it:

1. ATTCNT
2. ATTENT
3. ATTINQ (calls ATTCNT)
4. ATTRPT (calls ATTCNT)
5. ATTMNU (calls ATTENT, ATTINQ and ATTRPT)

- The set calls no program of another set, and no program of another set calls it.
- ATTENT calls nothing, but ATTCNT counts the ATDAY rows that ATTENT writes. Test the two together.

## Shared tables
The analyzer finds no program outside the set that reads or writes either table, and no trigger. Users outside the repository are unknown (gaps 1 and 5). The tables are therefore shared only between the RPG and Java versions of this set.

| Table | Outside this set | What must hold while RPG and Java both run |
| --- | --- | --- |
| ATEMP | No program found; rows are added directly to the table | Both versions only read it. Keep one table, not a copy for Java, or a new person will be missing in one version. |
| ATDAY | No program found | One row per person and day (unique key ADEMPN + ADDATE). ADDATE stays a number in yyyymmdd form, because ATTCNT builds its limits from the month times 100 (lines 15 to 17). ADTYPE stays `L` or `W`: ATTCNT ignores any other code without a message (lines 24 to 29). `D` is only a screen choice and must never be stored. |

- **Locking:** ATTENT holds no lock while its screen is open. It locks an existing ATDAY row only from the chain (line 84) to the delete or update (lines 87 and 91). If two users enter the same day, the last one wins without a message; Java and RPG together behave the same way.
- **Same new day entered twice at once:** both users can find no row (line 84) and both write (line 99). The second write breaks the unique key, and ATTENT has no error handling for it or for a row that stays locked. Java must handle both cases.
- **Counting during entry:** ATTCNT reads without locks. ATTRPT counts a person's total (line 19) and then each month (line 33) in separate calls, so entries made while it prints can make the months differ from the total.
- **Number ranges:** none. The set does not use GETNUM or NUMCTL; employee numbers come from ATEMP.
- **Library:** the programs find the tables through the library list, where STRATT adds ATTDTA last (line 3). Java must use the tables in ATTDTA.

## Shared helpers
None. The set uses no shared helper, so no RPG helper copy has to stay because of it.

ATTCNT is a helper inside the set only: ATTINQ (lines 80 and 121) and ATTRPT (lines 19 and 33) call it. Its RPG copy stays until both have moved, and until then a change to one copy must also be made in the other.

## Transactions
No program of this set uses commit or rollback. The analyzer lists none that writes several tables without commit; ATTENT is the only writer and writes only ATDAY. One group still belongs together:

| Group | Table | What a failure halfway leaves today |
| --- | --- | --- |
| ATTENT, one entry for a date range (loop lines 80 to 104; delete line 87, update line 91, write line 99) | ATDAY, one row per working day | The days before the failure are saved or deleted, the rest are not, and the message with the count (lines 106 to 110) is never shown. Entering the same range again completes it, because existing days are overwritten and missing days are skipped on delete. |

- **For Java:** treat one entry as one `UnitOfWork`. All-or-nothing differs from the RPG, which keeps the days already done, so a person must decide it.
- **Journaling:** database transactions need ATDAY to be journaled. ATTBLD does not start journaling and the repository shows none for this table. Check it on the IBM i.
- ATTCNT, ATTINQ, ATTRPT and ATTMNU update no table.

## Cut-over
**No call has to be removed from the RPG drivers.** MAINMNU, NITEJOB and MTHEND do not call this set. The only way in is STRATT.

| When | Remove or redirect | Lines |
| --- | --- | --- |
| Whole set goes live | STRATT: the call to ATTMNU | 5 |
| Only ATTENT goes live | ATTMNU option 1 | 30, prototype 7 |
| Only ATTINQ goes live | ATTMNU option 2 | 32, prototype 8 |
| Only ATTRPT goes live | ATTMNU option 3 | 34 to 35, prototype 9 to 12 |

- **Switching the whole set at once** is simplest: nothing outside depends on it. If it moves in parts, ATTINQ and ATTRPT can go first because they only read. Move ATTENT in one step, so that only one version writes ATDAY.
- If options are removed one by one, also remove their texts from screen ATTMNUD (lines 9 to 11).
- Removing the call in STRATT does not stop someone from calling ATTMNU or the other programs directly. Whether to remove the RPG programs or restrict them is a decision for a person.
- The repository does not show how users would start the Java version, and the Java target has no web page or report layout yet (`migration/target.md`). Until that is decided, the RPG screens and report cannot be replaced for users.
- **Before the switch:** compare Java with RPG for every person and month on the same tables. Operate the three RPG screens on an IBM i first (gap 10); without that, there is no observed behaviour to compare ATTENT and ATTINQ with.
- **Date limit:** the RPG accepts no day after 31 December 2026 (gap 3). A cut-over in 2027 therefore needs the new period decided first.
