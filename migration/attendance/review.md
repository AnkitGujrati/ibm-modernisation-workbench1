# Attendance: independent review of the rules

## Round 1

**Verdict: REJECT.** The corrections are small. One rule makes a false statement (finding 1) and one stored-data effect is missing (finding 2). Fix both, and preferably 3 to 5, before the owner approves. Everything else is precision or an extra question.

I read the RPG and DDS source and noted the behaviour before opening `rules.json`. I changed nothing in the repository.

## Findings

| # | Severity | Rule | Source lines | What differs | Input that shows it |
| --- | --- | --- | --- | --- | --- |
| 1 | Medium | ATTCNT-R01 | ATTCNT 15-17, 18-22 | **Wrong.** The rule says "a month that does not exist ... gives 0 days". That holds only when the range covers no real date. The limits are plain numbers, so a non-existing month at either end of a wider range still counts every real date between them. Java that returns 0 for an invalid month would follow the rule and differ from the RPG. | Employee 1001, sample data, PFROM 202600, PTO 202612 (or 202699). The range is 20260000 to 20261299 (or 20269999). RPG gives 9 L and 10 W; the rule gives 0 and 0. Only 202613 to 202613 gives 0. ATTINQ and the menu cannot send this; a direct call of ATTRPT or ATTCNT can. |
| 2 | Medium | ATTENT-R10, ATTENT-R11 (missing) | ATTENT 90, 98; ATTENTD.dspf 20 | **Missing.** NREAS has no CHECK(LC), so the 5250 screen turns the typed reason into capitals before it is stored. ATTENT-R08 says this for NTYPE only. R10 and R11 say just `ADREAS = NREAS`. Payroll had the same omission (EMPMNT-R07 in `migration/payroll/review.md`). Mark it "to verify on the IBM i", as R08 does. | Type L, reason `Family`. The RPG stores `FAMILY`; Java built from the rule stores `Family`. The sample data has mixed case because SQL loaded it. |
| 3 | Medium | ATTMNU-R01, R04, R05 (missing) | ATTMNU 21-39; ATTMNUD.dspf 13 | **Missing.** MOPT is an input/output field and is never cleared, so the last option stays on the menu. The rules mention retained values for the entry screen (ATTENT-R01) but not here. | Option 3, Enter, then Enter again. The report prints a second time, with the same message "Report printed". |
| 4 | Medium | ATTENT-R01 (consequence and question missing) | ATTENT 22-32, 86-87; ATTENTD.dspf 10-20 | **Imprecise.** The rule covers pressing Enter again on the same entry. It does not say that type D, the dates and the reason also carry over to the next person. There is no confirmation, so this can lose data. | Delete 1001 for 20260414. Then type only number 1002 and dates 20260416 to 20260416, meaning to add leave. Type is still D, so the existing leave day of 1002 is deleted: "1 days deleted". |
| 5 | Low | ATTINQ-R05; question of ATTRPT-R05 | ATTINQ 89-90; ATTCNT 24-29; ATTRPT 23-24 | **Inconsistent.** "500 people with at most 197 working days each stay below that" assumes no weekend rows. ATTCNT-R02 says weekend rows are counted if another tool added them. April to December has 275 calendar days, so 500 people can reach 137,500. The report question has the same assumption. | 500 people with an L row on all 275 days. TLEAV passes 99999 and ATTINQ stops with an error. ATTRPT prints 37500 instead of 137500. |
| 6 | Low | ATTENT-R07 | ATTENT 59, 63 | **Imprecise.** The rule describes only one of two mirrored cases. A last day before 1 April 2026 with a first day inside the period also gives "From date is after to date", not the period message. | NFROM 20260501, NTO 20260301. |
| 7 | Low | ATTENT-R02 | ATTENT 42-46, 86-87 | **Missing consequence.** The check also applies to type D. Days of a person who was removed from ATEMP can therefore not be deleted or corrected on the screen. | Remove 1001 from ATEMP, then enter 1001, 20260414 to 20260414, type D. Result: "Employee not found", and the row stays. |
| 8 | Low | ATTENT-R03 | ATTENT 41, 47; ATTENTD.dspf 11 | **Imprecise.** While a new number is typed, the name of the previous person is still shown beside it until Enter. The question also says the name appears "only after the days have been saved". That is true only when all checks pass; with a failed check the name appears and nothing is saved. | Save for 1001, then type 1002. "Asha Rao" is still shown. Separately: 1002 with a blank type shows "Ben Carter" and saves nothing. |
| 9 | Low | ATTINQ-R07 | ATTINQ 118, 132; ATTINQD.dspf 56-57 | **Missing output.** The months screen also shows the person's number and name (PEMPN, PNAME) in its heading. | Option 5 on 1001. |
| 10 | Low | ATTINQ-R03, R05, R06 | ATTINQ 78, 94; ATTINQD.dspf 18, 37-38 | **Missing.** The rules do not say what the user sees when ATEMP is empty: no lines, totals 0 and no message. ATTRPT-R02 does state this for the report. | Empty ATEMP, menu option 2. |
| 11 | Low | ATTRPT-R04 and ATTINQ-R07 | ATTRPT 29, 42; ATTINQ 120, 127 | **Imprecise.** Across a year end the loop runs through months 13 to 99 and also month 00 of the next year. In ATTRPT, PTO 999999 never ends: adding 1 to 999999 in a 6-digit field gives 0 under the default compiler setting. | ATTRPT called directly with 202612 and 202701 tries 202613 to 202699 and 202700. PTO 999999 loops. Neither is possible from the menu. |

## Questions to add
1. **Repeated entry (findings 3 and 4):** Should the type, the dates and the menu option be cleared after each action? Today a second Enter prints again, and a leftover D deletes days of the next person.
2. **Reason (finding 2):** Should the reason be kept as typed or stored in capitals as today? No screen or report in the set shows it. Is it needed?
3. **People:** Who adds, changes and removes people in ATEMP, and should the list come from the payroll employee master? `scope.md` gaps 1 and 2 raise this, but no rule carries the question, so the owner is not asked. ATTRPT-R02 asks only about people who leave.
4. **Half days:** ATTCNT-R03 and R04 state that there are none. One row per date also means a day cannot be part leave and part work from home. Should that stay?

The existing questions are otherwise relevant and follow from the source.

## What I checked and found correct
- **ATTCNT:** key positioning, both range ends included, stop at the first later date, end of file, counters reset on every call, and other codes ignored. All arithmetic is on whole numbers and fits its fields, so no rounding applies.
- **ATTENT:** order of the checks (person, from date, to date, period, order, type), both limits allowed, weekend calculation, replace, add and delete paths, count and message text, locks, duplicate key and partly saved ranges. I recalculated 197 Monday-to-Friday dates.
- **ATTINQ:** month check, new months used before option 5, rejected months replaced by the last accepted ones, limit of 500, option 5 for several people, and F3 and F12 on both screens.
- **ATTRPT:** heading, person and month lines, totals taken from the whole-period call, page overflow before person and month lines but not before the totals, and an empty table.
- **ATTMNU:** all options, the fixed months and the message texts.
- **Overflow:** the difference is stated correctly. The free-format total in ATTINQ stops with an error; the fixed-format total in ATTRPT loses its high digits.
- **Sample data:** 243 rows (96 L, 147 W), no weekend dates and no duplicate keys, as `scope.md` says.
- **Tools:** `check-rules attendance` passes (46 rules, 46 of 46 lines). It proves coverage, not wording. `rules.md` matches `rules.json`; I rendered it again in a scratch copy and found no difference.

## Limits of this review
- **The emulator cannot run this set today.** `run ATTRPT` stops with "ATTCNT L18 SETLL: only *LOVAL is supported". My inputs above are worked out by hand from the source. The emulator needs keyed SETLL and READE before the Java step can compare ATTCNT and ATTRPT with the RPG.
- **Screen behaviour is not proven by the repository:** capitals, values kept on the screen, and no data sent with F12. It follows from the DDS and normal 5250 behaviour. Check it on an IBM i.
- The README says the programs have not been compiled on an IBM i, so there is no real output to compare with.

## Round 2

**Verdict: ACCEPT, with one number to correct before the owner sees the questions (N1).** All 11 earlier findings are closed and all 4 extra questions are there. The corrected text has one wrong number and one incomplete list, both low severity. Neither would lead to wrong Java.

I compared commit 8151b81 with ad51546 and checked every changed line against the RPG and DDS source.

### Earlier findings

| # | Rule | Status | Check |
| --- | --- | --- | --- |
| 1 | ATTCNT-R01 | Closed | It now says a non-existing month is used as a plain number. 202600 to 202612 gives 20260000 to 20261299, which is right. |
| 2 | ATTENT-R10, R11 | Closed | Both state that the reason is stored in capitals, marked "to verify on the IBM i". |
| 3 | ATTMNU-R01, R04, R05 | Closed | The option stays on the menu, and Enter prints again. |
| 4 | ATTENT-R01 | Closed | The leftover type D and its effect on the next person are described. |
| 5 | ATTINQ-R05, ATTRPT-R05 | Closed | Weekend rows are now included. The new number in ATTRPT-R05 is wrong; see N1. |
| 6 | ATTENT-R07 | Closed | The mirrored case is added with a correct example. A third combination is still missing; see N2. |
| 7 | ATTENT-R02 | Closed | Days of a removed person cannot be changed or deleted on this screen. |
| 8 | ATTENT-R03 | Closed | The previous name stays until Enter, and the question is now accurate. |
| 9 | ATTINQ-R07 | Closed | The person's number and name in the heading are added. |
| 10 | ATTINQ-R03, R05 | Closed | An empty list is described: no lines, no message, totals 0. |
| 11 | ATTRPT-R04, ATTINQ-R07 | Closed | Month 00 is in both rules, and the endless loop with PTO 999999 is in ATTRPT-R04. |

**Extra questions:** all four are present.
- Repeated entry: ATTENT-R01 and ATTMNU-R05
- Reason: ATTENT-R11
- People: ATTRPT-R02
- Half days: ATTCNT-R03

### New findings

| # | Severity | Rule | Source lines | What is wrong | Input that shows it |
| --- | --- | --- | --- | --- | --- |
| N1 | Low | ATTRPT-R05, question | ATTRPT 23-24 | "More than 360 people are enough" is wrong. With 275 days each, it takes at least 364 people to pass 99,999. Write "364 people are enough". | 361 people x 275 days = 99,275, which still fits. 363 x 275 = 99,825 fits. 364 x 275 = 100,100 does not. |
| N2 | Low | ATTENT-R07 | ATTENT 59, 63 | The text says "two cases", but there is a third: a first day after the period together with a last day before it. The reason given in the rule is right and covers this case too. Write "for example" instead of "in two cases", or add the third. | NFROM 20270101, NTO 20260301 gives "From date is after to date". |

### Numbers checked
- **Correct:** 197 working days, 275 calendar days, 500 x 197 = 98,500, 500 x 275 = 137,500, the ranges in ATTCNT-R01, months 202613 to 202699 and 202700, and 999999 + 1 giving 0 in a 6-digit field under the default compiler setting.
- **"More than 500 people" (ATTRPT-R05):** correct as a minimum. The exact number is 508 (508 x 197 = 100,076).
- **Wrong:** only the 360 in N1.

### Tools and limits
- `check-rules attendance` passes: 46 rules, 46 of 46 lines. This proves coverage, not wording.
- `rules.md` matches `rules.json`. I rendered it again in a scratch copy and found no difference.
- The limits from round 1 still apply. In that round the emulator could not run ATTCNT (keyed SETLL), and I did not try it again. Screen behaviour still needs a check on an IBM i.
- I changed nothing in the repository.
## migration/payroll/
# Payroll: review of the Java

Independent review by the equivalence-reviewer.

## Round 1: REJECT

No wrong result was found in gross, overtime, tax, net, totals, routing, order or reruns. Rejected for two behaviours that were not kept:

| # | Severity | Rule | What differed | Resolution |
| --- | --- | --- | --- | --- |
| 1 | High | EMPMNT-R10, PAYCALC-R14 | On Db2 for i a row lock would end when the cursor closed, so one user could overwrite another's change | Db2 dialect holds the lock until commit |
| 2 | High | EMPMNT-R07 | The 5250 screen turns typed letters into capitals; the Java stored `a`, which stops pay | Typed department and status are stored as capitals |
| 3 | Medium | PAYCALC-R02 | Payroll could wait for an open change screen; RPG does not | Plain reads use `WITH UR`; PAYHIST uses `WITH CS`, because pay can now be undone |
| 4 | Medium | comparison | Oversized totals and stopped runs were never compared | Added; coverage is now enforced |
| 5 | Medium | emulator | Does not write tables after a stop | Accepted: what is left after a stop differs by the approved change PAYCALC-R13; covered by unit tests |
| 6 | Medium | PAYREG-R03 | Repeated headings, page numbers and page overflow do not exist | Deferred, see below |
| 7 | Low | project | No program connects the JDBC repositories to a real database yet | Open |
| 8 | Low | AuditLogService | A long user name stopped a rate change | Refused at start instead |
| 9 | Low | PAYREG | Java prints at the end, RPG while reading | Accepted |
| 10 | Low | comparison | Coverage was printed but not enforced | Enforced from 100 runs |

## Round 2: ACCEPT, for the Java as built and tested on H2

Not a release for cut-over. Small points from this round are corrected: letters whose capital is longer, the README, the coverage counter, and PAYREG-R03 now shows as not complete in `check-trace`.

## Before the owner accepts the result

- PAYREG-R03 is deferred: no repeated headings, page numbers or page overflow until the report layout is designed.
- Two rule texts were made more precise after approval, EMPMNT-R07 (capitals) and PAYREG-R08 (oversized totals). Both describe what the RPG already does.
- The rules were approved in chat with loose wording; see `approvals.json`.

## Before cut-over

- Run the Db2 parts on an IBM i: lock clauses, `WITH UR` and `WITH CS`, `RRN(PAYHIST)`, journaling, capitals on the 5250 screen, `TRUNCNBR`.
- Write the start-up code that connects the JDBC repositories to the database.
- Payroll reads the employee without waiting, so in a very short moment it could see a rate that is then undone (EMPMNT-R09). Accept it, or check `USE CURRENTLY COMMITTED` on the IBM i.
- The screen builder must know: capitals are decided for the whole field, not letter by letter as typed.
.claude:
.
..
agents
skills

.claude/agents:
.
..
dependency-mapper.md
equivalence-reviewer.md
inventory-analyst.md
java-builder.md
rules-extractor.md
test-writer.md

.claude/skills:
.
..
migrate-set
