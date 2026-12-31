# Review of the attendance Java

**Verdict: ACCEPT the Java logic.** The 66 H2 database tests have since run in GitHub Actions (run 52932709226, 31 December 2026): 144 tests, 0 failed, 0 skipped.

No difference was found in any calculation, limit, message, check order, saved value or screen order that a menu user can reach with fewer than 13 people, apart from the deferred print layout.

| # | Severity | Finding | Status |
| --- | --- | --- | --- |
| 1 | Medium, platform knowledge | `JdbcUnitOfWork` uses a transaction. Db2 for i normally refuses changes to a table that is not journaled (SQL7008), and ATTBLD starts no journaling | Open. Before use on an IBM i: check ATDAY, then journal it or save without commitment control, and try one real save |
| 2 | Medium, test gap | Swapped columns in the JDBC row readers are only caught by the H2 tests, which are skipped without Maven | Closed: the GitHub Actions job passed with none skipped |
| 3 | Low | ATTINQ-R04: option 5, Page Down, then F12, with 13 or more people, may show the months on the real screen; Java only refreshes | Open. Try on the IBM i |
| 4 | Low, command line only | Two reports in one session overwrite REPORT.csv (ATTRPT-R09) | Open |
| 5 | Low, command line only | Capitals of a few special letters give characters outside CCSID 37 | Open |
| 6 | Low, test gap | The people total above 99,999 has no test of its own | Open |
| 7 | Low, direct call only | End month 999999 would never end in RPG; Java ends | No change needed |

## Evidence
- 144 tests: all passed in GitHub Actions, none skipped.
- Reports compared with the RPG source in the emulator: 180 by the reviewer (4,896 lines) and 200 by the lead (4,811 lines, seed 7), all equal.
- 150 random menu sessions compared with a second reading of ATTMNU, ATTENT and ATTINQ, no difference. That checks a reading of the RPG, not a real screen.
- 36 planted errors: 31 caught; three only H2 can catch, one is finding 6, one had no effect.
- The Java report for the sample data equals, on all 93 lines, the report ATTRPT printed on PUB400 (IBM i 7.5) on 30 December 2026.

## Not proven
- Any SQL on Db2 for i: journaling, lock waiting, library list. No program opens a database connection yet.
- The three RPG screens have not been operated on an IBM i.
- Print layout (ATTRPT-R08, ATTRPT-R10) is not built; the owner decides whether it may wait.
