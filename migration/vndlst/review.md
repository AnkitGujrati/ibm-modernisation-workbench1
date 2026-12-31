# Vendor listing: final review

Verdict: **ACCEPT**, by the equivalence-reviewer agent, on 2026-12-31. All findings are low.

| # | Rule | Finding | State |
| --- | --- | --- | --- |
| 1 | R14 | When the caller gives no choice, Java stops with an error at the first vendor. The RPG source does not show what the RPG does when that vendor is active | Open, for the person. The menu always gives a choice |
| 2 | R07 | The comparison tool did not test very large totals with mixed signs | Mixed-sign cases added |
| 3 | R09 | After page 9999 Java prints 0000; no rule covers it | Left: needs 540,000 vendors |
| 4 | R01 | Java refuses a choice longer than one character, such as YES | Left: the menu always sends one character |
| 5 | R10 | Java refuses an overflow line of 6 or lower | Left: not a realistic setting |
| 6 | - | scope.md said that the layout comes later | Corrected |

## How it was checked
- The reviewer wrote its own printer simulator from the RPG and DDS: 400 random reports were equal to the Java pages.
- The reviewer broke the Java in 24 ways. The tests caught 21. Two others are finding 3; the last, swapped database columns, can only be caught by the database tests.

## Not proven
- Nothing has run on Db2 for i. The 4 database tests passed on GitHub Actions with H2 (run 52958087993, all 50 tests).
- The page was not compared with a real printout. 66 lines, a new page after line 60 and the date order are assumptions.
- The digit loss of R07 assumes the compiler default TRUNCNBR(*YES).
