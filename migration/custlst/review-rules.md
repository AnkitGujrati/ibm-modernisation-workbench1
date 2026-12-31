# Customer listing: review of the rules

Verdict: **ACCEPT** in the second round, by the equivalence-reviewer agent, on 2026-12-31. The first round was REJECT with two medium findings.

| # | Severity | Finding | Result |
| --- | --- | --- | --- |
| 1 | Medium | R08 and R09 asked about one defect (customers without a region) as two choices that could contradict each other | One question on R08; R09 follows it |
| 2 | Medium | scope.md named a decision about customers on hold and closed customers that nobody was asked for | Asked in R01 |
| 3 to 10 | Low | Totals on the next page, text order, page settings, wording | Fixed |

Checked with the RPG in the emulator: a blank region before EST and WST, only blank regions, negative balances, no customers, lost digits, mixed region codes.

## For the next steps
- If the person chooses (b) for R08, R05, R06 and R09 change with it. No "No region" line is printed when every customer has a region.
- R14 has one exception: with an overflow line of 65 or 66 the headings can follow on the page where a region total landed (R15).

## Assumptions
Page of 66 lines with a new page after line 60, date as month-day-year, text order of code page 37, compiler default TRUNCNBR(*YES). Nothing was run on an IBM i and there is no real printout.
