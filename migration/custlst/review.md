# Customer listing: final review

Verdict: **ACCEPT**, by the equivalence-reviewer agent, on 2026-12-31. No input was found on which Java differs from the RPG and the approved change.

| # | Severity | Finding | State |
| --- | --- | --- | --- |
| 1 | Medium, in the tests | No test had a "No region" total of exactly zero, so a missing line would not have been noticed. The Java was right | Closed: four tests added, and the comparison now always asks for the approved result |
| 2 | Low | A region code with a character outside code page 37, such as the euro sign, stops the listing with an error. The RPG has no such check | Left: such a code has no known place in the order |
| 3 | Low | The approval was not recorded word for word | Corrected |

## How it was checked
- The reviewer wrote its own model of the printed page from the RPG and DDS: 3,801 tables, about 1.09 million lines, 0 differences.
- 1,657 of those tables have no blank region. There the approved result and the plain RPG result are the same, and Java matches both: the change does nothing more than what was approved.
- Faults put into copies of the Java are found by the tests; the one that was not is finding 1.

## Not proven
- Nothing has run on Db2 for i or on an IBM i.
- The 5 database tests ran on GitHub with H2, a test database (run 52990766498, all 67 tests passed).
- The page was not compared with a real printout. 66 lines, a new page after line 60, the date order and the text order of the regions are assumptions.
- The digit loss of R12 assumes the compiler default TRUNCNBR(*YES).
