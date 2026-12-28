# Attendance: independent review of the Java

## Round 1

**Verdict: REJECT, because of the side-by-side check. I found no wrong result in the Java.**

The dashboard can show "changed as approved" when the Java is wrong in one of the 13 changed rules. I removed the transaction for ATTENT-R15 in a scratch copy. Half an entry was then saved, and the dashboard still said PASS. The Java tests do catch this fault, but the owner approves from the dashboard, and `migration/README.md` says a changed rule differs "exactly where you approved a change". Fix finding 1. Findings 2 to 4 are small and worth fixing with it.

The Java itself could be accepted as built and tested on H2, with the page layout deferred. It is not ready for cut-over.

## Findings

| # | Severity | Rule or class | RPG lines | What differs | Input that shows it |
| --- | --- | --- | --- | --- | --- |
| 1 | **High** (proof, not Java) | `tools/dashboard/engine.js`, `run()`; scenarios with `changed` | ATTENT 80-104; ATTINQ 78, 119-128 | For a scenario with `changed`, any difference counts as approved once the `expect` lines are present. Extra, missing or wrong lines are not reported. If both sides give the same wrong line, that is not reported either. | See "Faults the dashboard missed". |
| 2 | Medium | ATTRPT-R06, R07, page number of R01 | ATTRPT 3, 25, 39, 46, 50-55 | Approved as "keep", but the Java has no pages, repeated heading or page number. This is stated openly in the code, `trace.json` and `notCompared`. I found no owner decision on the deferral. | A report longer than one page. |
| 3 | Low | Dashboard report form; emulator step limit | ATTRPT 28-43 | The form accepts any months, and the emulator runs inside the server process without a time limit. The page cannot respond meanwhile. | 202604 to 209912 took 16 seconds for the RPG side. 999999 to 999999 with one person had not ended after about 8 minutes; the RPG loop is endless there. Avoid this in a demonstration. |
| 4 | Low | Emulator `screenAsk`, capitals | ATTENTD.dspf 20; ATTENT 90, 98 | The emulator uses JavaScript capitals, so one letter can become two. The Java keeps the length, which is the more plausible 5250 behaviour. The dashboard reports a false difference. | Reason `Straße`: emulator `STRASSE`, Java `STRAßE`. |
| 5 | Low | Emulator `read()` for typed text | ATTENTD.dspf 17 | Text that is too long is cut and then saved; the Java refuses it. A 5250 field cannot send it, but the dashboard form can. | Type `LW`: the emulator saves L, the Java stops. |
| 6 | Low | `server.js check`, `junit()` | - | RESULT includes the last saved Maven results, even if the source changed later. An old failure or an old pass can decide the result. | Change the Java, then run `check` without `mvn test`. |
| 7 | Low | `ScriptedScreens.askOption` | ATTMNU 21-39 | The `0` in `MENU\|0` is a constant in the test adapter. The scenarios for ATTMNU-R01 and R05 therefore prove little about the real menu. The rule rests on the `MenuScreen` contract, which the later screen must follow. | Option 3, then Enter. |
| 8 | Low | `JdbcUnitOfWork.execute` | ATTENT 80-104 | If the commit succeeds but switching auto-commit back fails, the user gets an error although everything was saved. | Connection lost just after the commit. Found by reading, not run. |
| 9 | Low | `notCompared` | ATTRPT 29, 42; 22 | Two parts are compared nowhere and not listed: the loop ending at 999999 (ATTRPT-R04), and more than 99,999 people (ATTRPT-R05). Java tests cover both. | ATTRPT 999912 to 999999. |

### Faults the dashboard missed

Each fault was put into the Java in a scratch copy. The dashboard ran without old Maven results.

| Fault | Dashboard | Java tests |
| --- | --- | --- |
| No transaction in `DayEntryService` (ATTENT-R15) | **PASS** | 19 failures |
| Person 250 missing from a list of 501 (ATTINQ-R03) | **PASS** | 2 failures |
| December counted wrongly when the months cross a year end (ATTINQ-R07) | **PASS** | 2 failures |

In the first case both sides kept `ATDAY|1001|20260420|L|TRIP`, although the Java must save nothing. The scenario's result was "changed", with no note.

The dashboard did catch the other six faults:
- Saturdays saved
- type not cleared
- wrong order of the date checks
- F12 ending the inquiry
- no calendar step after December
- upper date limit 31 instead of 99

**Suggested fix:** for a changed scenario, compare the complete Java output, and the complete RPG output, with the expected lines. Or list each allowed difference and report every other one. Then repeat the three faults above.

## Java against the RPG

I read the RPG first and then the Java. These match the RPG or the approved change:

- **ATTCNT:** plain-number limits, both ends included, other codes ignored, counters start at 0.
- **ATTENT:** order of checks, name shown, weekends, replace, add, delete, count and messages. The type is cleared only after success, also with 0 days.
- **ATTENT-R15:** one transaction per entry, rollback on a locked row or duplicate key, and other failures passed on as errors. A failed rollback is not reported as "Nothing saved".
- **ATTINQ:** new months apply before option 5, refused months keep the old ones, F3 and F12 on both screens, no limit of 500.
- **ATTRPT:** totals come from the whole-period call, there are no lines for empty months, and calendar steps always end.
- **ATTMNU:** options, messages and period setting.
- **Arithmetic:** whole numbers only, so there is no rounding. No overflow was found within the field sizes.

**Tests:** expected values are worked out from the RPG, with line numbers and calendar arithmetic, not copied from the Java.

## The emulator

For what these five programs use, it follows the RPG rules as I know them:
- **Files:** keyed SETLL and READE, CHAIN, READ
- **Screens:** READC, clearing and writing of subfiles, F3 and F12 sending no data
- **Dates and procedures:** TEST(DE), %DIFF, %REM, procedures
- **Overflow:** fixed-format ADD drops high digits, EVAL stops

To rule out agreement for the wrong reason, I wrote a separate model of the programs from the source. In 500 random cases (20,545 lines), the model, the emulator and the Java agreed, allowing for the approved changes. The cases included unsorted people, number 0, weekend rows, odd codes, untouched fields and months such as 202600.

These gaps do not affect the set today:
- WRITE never fails on a duplicate key. ATTENT writes only after a CHAIN that found nothing.
- Page overflow is not modelled, so *IN80 is never set.
- Parameter sizes between programs are not checked. I compared them by hand and they match.

## Scenarios

- **Expected lines:** those I checked follow from the source. I recounted the sample data: 96 L and 147 W in total, 9 and 10 for 1001.
- **`approved`:** allows only the cleared type after a save or delete, and the cleared menu option. The gap is in the engine (finding 1).
- **`notCompared`:** the reasons given are true; finding 9 lists what is missing.
- **ATTINQ-R07 across a year end:** the RPG side only shows that the months are refused, not months 13 to 99. The program cannot reach those.

## What I ran

| Check | Result |
| --- | --- |
| `mvn -f java/attendance/pom.xml test` | 182 passed, 0 failed, 0 skipped |
| Emulator tests | 14 passed |
| `check attendance 100` with seeds 73519, 90210 and 31337 | PASS, 0 different |
| `check-rules`, `check-trace` | PASS; ATTRPT-R01, R06 and R07 shown as NOT COMPLETE |

The repository moved from baa9858 to 5d3a113 during the review. The Java, RPG, scenarios, `engine.js` and `run.js` did not change. Seed 31337 ran on the new commit. I changed no tracked files.

## Before the owner accepts

- Fix finding 1.
- Ask the owner to accept that page layout is deferred (finding 2).

## Before cut-over, on an IBM i

- Run the Db2 lock clauses, `WITH UR` and the SQL states; they have only been checked as text.
- Start journaling for ATDAY. ATTBLD does not do it, and the transaction needs it.
- With `WITH UR`, a count can include days of an entry that is then undone.
- Check capitals, F12, values that stay on the screen, and that indicator 31 keeps its value after EXFMT (ATTINQ line 52).
- Real screens, a printed report and start-up code that connects the JDBC classes to a database do not exist yet.

## Round 2

**Verdict: ACCEPT, for the Java as built and tested on H2.** No high or medium finding is open, except the owner's decision on finding 2 (page layout). This is not a release for cut-over; the IBM i list from round 1 still applies.

I reviewed `git diff 5d3a113 HEAD` (commit a874db7) and changed no tracked files.

### Correction to round 1

One of my three "faults the dashboard missed" was not a real fault. The December change made the Java count 202612 to 202613, which adds only a month 13 that has no real dates. The Java tests pass with it. The "2 failures" I reported were left over from a different fault, so that row in round 1 is wrong. The other two were real, and I ran both again. Finding 1 was still valid.

### Earlier findings

| # | Status | What I confirmed |
| --- | --- | --- |
| 1 | Closed | A changed scenario now fails on any one-sided line that is not listed, and on any listed line that is missing. Both real faults from round 1 are caught. |
| 2 | Open, owner decides | Pages, repeated heading and page number are still missing. The rules show as "not compared" or "partly compared". |
| 3 | Closed | 999999 to 999999 stops after 15 seconds with a clear message. The server still cannot respond during those seconds. The slowest normal scenario took 2.7 seconds on the RPG side. |
| 4 | Closed | `Straße` now gives the same result on both sides. |
| 5 | Closed | Both sides refuse `LW`. The form still shows "different", because both stopped; the note gives both reasons. |
| 6 | Closed | After a source file became newer than the Maven results, the results were ignored. |
| 7 | Closed | ATTMNU-R01 and R05 have the "partly compared" reason and still count as "changed". |
| 8 | Closed | A failure after the commit or rollback is logged and no longer changes what the user is told. Auto-commit is still not switched on after a failed rollback. Both new tests check this correctly. |
| 9 | Closed | ATTRPT-R04 and R05 have the "partly compared" reason and still count as "changed". |

`page.html` contains the "Partly compared" text. I checked the data and the page code, not the page in a browser. The terminal check lists only the rules that are not compared at all.

### Faults tried in scratch copies

| Fault | Dashboard |
| --- | --- |
| No transaction (ATTENT-R15) | Caught |
| Person 250 missing from 501 (ATTINQ-R03) | Caught |
| December shows the days of May to December when the months cross a year end (ATTINQ-R07) | Caught |
| Type also cleared after a failed check (near the `approved` difference) | Caught |
| Reason also cleared after a save (near the `approved` difference) | Caught |
| Sundays saved, in both the RPG copy and the Java | Caught |
| Wrong message text, in both | Caught |
| Name of person 250 wrong, in both | **Missed**, see N1 |
| January 2027 also counts February (ATTINQ-R07) | **Missed**, see N2 |

### New findings

| # | Severity | Where | What is wrong | Input that shows it |
| --- | --- | --- | --- | --- |
| N1 | Low | `engine.js`, `run()` | A wrong line that both sides give is reported only if a scenario lists the right line. It needs the same fault on both sides, so it is unlikely. My separate model of the RPG also covers this risk for the current code. | Scenario "501 people": only person 501 is listed, so the same wrong name for person 250 on both sides passes. |
| N2 | Low | Scenario "Months across a year end"; `DayInquiryServiceTest#monthStepsFollowTheCalendar` | Neither has days in the month after the one being checked, so a January line that also counts February passes both the dashboard and all 184 Java tests. The current Java is correct. | Period to 202712, months 202612 to 202701, one L on 20270201: January must show 0. Add this row to the scenario, and a February day to the Java test. |

Neither blocks acceptance. N2 is worth adding because it is one row in each place.

### What I ran

| Check | Result |
| --- | --- |
| `mvn -f java/attendance/pom.xml test` | 184 passed, 0 failed, 0 skipped |
| `check attendance 100 60606` | PASS: 30 the same, 13 changed as approved, 3 not compared, 0 different |
| `check payroll 100 60606` (it uses the same engine) | PASS, 0 different |
| Emulator tests | 14 passed |
| `check-rules` and `check-trace` for attendance | PASS |
| My separate model against the emulator and the Java, 200 new random cases | 8,219 lines, 0 different |
| Nine faults above and the December recheck, in copies | See the table and the correction |
