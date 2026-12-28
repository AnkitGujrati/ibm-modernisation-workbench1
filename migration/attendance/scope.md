# Leave and WFH days: scope

## Purpose
A user records whole days of leave (`L`) or work from home (`W`) for a person, from 1 April to 31 December 2026. The set then shows on screen and in a printed report how many days of each type every person took, in total and by month.

## Business flow
1. People exist in ATEMP. **No program puts them there** (gap 1).
2. ATTENT takes a person, a date range and a type. It writes, changes or deletes one ATDAY row for each Monday to Friday in the range.
3. ATTINQ lists the people in ATEMP with their totals for a range of months. Option 5 shows one person month by month.
4. ATTRPT prints the same counts for everyone, a line for each month that has days, and the totals.
5. ATTCNT does the counting in ATDAY for both ATTINQ and ATTRPT.

The screen and the printed report are the last outputs. No program outside the set reads ATDAY.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| ATTMNU | set | Menu with three options |
| ATTENT | set | Enters, changes or deletes leave and WFH days for a date range |
| ATTINQ | set | Shows the days of each person, and the months of one person |
| ATTCNT | set | Counts the leave and WFH days of one person between two months |
| ATTRPT | set | Prints all people, their months and the totals |

ATTCNT and ATTRPT are fixed-format; the other three are free-format. The set uses no shared helper and calls no program of another set.

## Tables
| Table | Key | Used by this set | Filled by |
| --- | --- | --- | --- |
| ATEMP | AEEMPN, unique | Read by ATTENT, ATTINQ and ATTRPT | No program (gap 1). `ATTDATA.sql` inserts 10 made-up people |
| ATDAY | ADEMPN + ADDATE, unique | Read by ATTCNT; read, written, updated and deleted by ATTENT | ATTENT. `ATTDATA.sql` inserts 243 made-up days (96 `L`, 147 `W`) |

The analyzer lists ATEMP under `readButNeverInserted`. It does not count the SQL script, which is sample data to "run once, on empty tables" (ATTDATA.sql line 2).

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
| ATTENT | Menu option 1 (ATTMNU line 30) |
| ATTINQ | Menu option 2 (ATTMNU line 32) |
| ATTRPT | Menu option 3, always with months 202604 to 202612 (ATTMNU lines 18, 19 and 34) |
| ATTCNT | ATTINQ lines 80 and 121; ATTRPT lines 19 and 33 |

- Nothing in the repository calls STRATT; ATTENDANCE-README.md tells the user to run `CALL ATTDTA/STRATT`. No command, job schedule entry or MAINMNU option starts this set.
- CL program ATTBLD creates the files and programs in library ATTDTA. It is an installation step, not part of daily work. The other sets use library ORDDTA.

## Gaps
Missing sources
1. **People.** No program adds, changes or removes ATEMP rows; ATTENDANCE-README.md only says "add them to ATEMP". Find out: who maintains the table, with what tool, and what happens to a person's days when they leave.
2. **Link to the employee master.** EMPMAST (payroll) also holds number, name and department in fields of the same size, but no program connects the two tables. Find out: whether ATEMP should be a copy of EMPMAST, and whether the numbers mean the same people.

Missing steps
3. **After 31 December 2026.** The period is fixed in ATTENT (lines 13 and 14), ATTINQ (lines 25 and 26) and ATTMNU (lines 18 and 19). Later days cannot be entered, seen in the inquiry or reported from the menu. Find out: whether the set is needed for 2027, and who sets the period.
4. **Seeing the days themselves.** No screen or report shows single dates or the reason (ADREAS); there are only counts. Find out: how users check what was entered, and whether the reason is used anywhere.
5. **Approval and history.** ATTENT saves at once and overwrites or deletes existing days. No program records who did it or when, or asks for approval. Find out: whether approval happens elsewhere and whether a history is required.
6. **Use of the counts.** No program compares leave with an allowance or passes days to payroll. Find out: who uses the report, and whether pay or leave balances depend on it.
7. **Public holidays.** They are not known to the program (ATTENDANCE-README.md), so a range across one records it as leave or WFH. Find out: whether users correct this by hand.

Behaviour that needs a decision
8. **More than 500 people.** ATTINQ stops after 500 people without a message (lines 27 and 78), so its totals would then be lower than those of ATTRPT, which has no limit. Find out: how many people there are.

Not in the repository
9. **Real use.** ATTENDANCE-README.md says the people and days are made up and the programs have not been compiled on an IBM i. Find out: whether a live version with real data exists. Without one there is no real output to compare Java with.
10. **Access.** No authority settings exist, and no program in the set checks the user. Find out: who may enter or delete days for other people.

## Build order
Called programs first, as the analyzer gives it:

1. ATTCNT
2. ATTENT
3. ATTINQ (calls ATTCNT)
4. ATTRPT (calls ATTCNT)
5. ATTMNU (calls ATTENT, ATTINQ and ATTRPT)

- The set calls no program of another set, and no program outside the set calls it.
- ATTENT and ATTCNT do not call each other, but ATTCNT counts the rows that ATTENT writes. Test them together at least once.
- ATTBLD (lines 11 to 15) compiles in another order: ATTCNT, ATTRPT, ATTENT, ATTINQ, ATTMNU. Both orders work, because the calls are external program calls.

## Shared tables
"Outside" means RPG, CL or SQL sources that are not in this set. Writers outside the repository are unknown (gap 1).

| Table | Outside this set | What must hold while RPG and Java both run |
| --- | --- | --- |
| ATEMP | No program found. Sample data from `ATTDATA.sql` only | The set only reads it, without locks. RPG and Java must read the same table, so that whoever adds people does it once. |
| ATDAY | No program found. Sample data from `ATTDATA.sql` only | One row for each person and date; keep the unique key. ADDATE stays a number in yyyymmdd form, because ATTCNT compares it with month x 100 and month x 100 + 99 (lines 15 to 17). ADTYPE stays `L` or `W`: ATTCNT ignores any other code without a message. `D` is a screen choice only and is never stored. |

**Locking in ATTENT**
- It locks one ATDAY row at a time, from the chain (line 84) to the delete or update (lines 87 and 91). No lock is held while the screen is open.
- If two users save the same person and date, the last one wins. Neither sees that the other's entry was replaced.
- If another job adds the same row between the chain (line 84) and the write (line 99), the write fails on the unique key. ATTENT does not handle this, nor a row that stays locked by another job. Java must expect both cases, whether the other job is RPG or Java.

**Number ranges:** none. The set does not call GETNUM or use NUMCTL; employee numbers come from ATEMP.

**Library:** STRATT finds the tables by adding ATTDTA to the library list (line 3). Java must be pointed at ATTDTA; the other sets use ORDDTA.

## Shared helpers
None. The set uses no helper of another set, and no RPG program outside the set needs one of its programs.

Inside the set, ATTCNT serves both ATTINQ and ATTRPT. If these two move at different times, the RPG copy of ATTCNT stays until both have moved, and until then both versions must count in the same way.

## Transactions
No program of this set uses commit or rollback. The analyzer finds none that writes several tables without commit, because only ATTENT writes, and only to ATDAY. One group still belongs together:

| Group | Table | What a failure halfway leaves today |
| --- | --- | --- |
| ATTENT, one save of a date range (SAVEDAYS, lines 80 to 104) | ATDAY, one row for each Monday to Friday, at most 197 for the whole period | The days before the failure are saved or deleted and the later ones are not. No message says where it stopped. Entering the same range again completes it. |

- **For Java:** make one save one `UnitOfWork`. This differs from the RPG, which keeps the days done so far, and it holds the locks of all changed rows until the end. A person should confirm the choice.
- **Reading while someone saves:** ATTINQ and ATTRPT call ATTCNT separately for the total and for each month (ATTINQ lines 80 and 121, ATTRPT lines 19 and 33). If ATTENT saves in between, a person's months may not add up to the total. This is not an update group, but it can explain a difference when RPG and Java output are compared.
- **Journaling:** database transactions need ATDAY to be journaled. ATTBLD creates it (line 6) without starting journaling, and the repository shows no other setting. Check this on the IBM i.

## Cut-over
No driver outside the set calls it: not MAINMNU, NITEJOB, MTHEND or any command. The only calls to change are in its own starter and menu.

| Way to switch | Remove or redirect | Lines |
| --- | --- | --- |
| Whole set at once | STRATT, call of ATTMNU | 5 |
| Option 1 only | ATTMNU, call of ATTENT | 30 |
| Option 2 only | ATTMNU, call of ATTINQ | 32 |
| Option 3 only | ATTMNU, call of ATTRPT | 34 |

- **Whole set at once is the simplest:** one call to remove and no period with two versions.
- **In parts:** ATTINQ and ATTRPT only read, so their Java versions can run beside the RPG on the same tables and be compared. ATTENT should have one live version at a time. If an option is removed, also remove its text from screen ATTMNUD (lines 9 to 11).
- Taking the call out of STRATT does not stop anyone from calling ATTMNU, ATTENT, ATTINQ or ATTRPT directly. Remove or lock the RPG programs after the switch.
- The repository does not show how a user would start the Java version, and `migration/target.md` plans no web page or report layout yet. Users cannot switch until there is a screen and a printed report. That needs a decision.
- **Before the switch:** check that ATDAY holds only `L` and `W`, and that every ADEMPN exists in ATEMP. Neither table definition enforces this, and ATTINQ and ATTRPT leave out the days of people who are not in ATEMP. No program reports either case, so it needs a query.
- **Timing:** the fixed period ends on 31 December 2026 (gap 3). Decide on the period after that before choosing a date.
