# Vendor listing: review of the rules

Verdict: **ACCEPT** in the second round, by the equivalence-reviewer agent, on 2026-12-31. The first round was REJECT with two medium findings.

| # | Severity | Finding | Result |
| --- | --- | --- | --- |
| 1 | Medium | R08 and R12: with no vendor listed, the total is on line 8, not two lines below the last line | Fixed |
| 2 | Medium | Nobody was asked whether Java must produce the printed page or only the lines and total | Asked in R09; R10 depends on it |
| 3 to 9 | Low | Wording of R01, R02, R04, R07, R09, R11, R14 and the locking note in scope.md | Fixed |

Checked by running the RPG in the emulator on sample vendors: `N` lists 3 vendors, total 70.15; `Y` lists 5, total 579.15; an empty table gives a total of 0.00.

## Still open
- If the choice between active and all vendors stays, what does Java do when the caller gives none? To be settled with R01.
- Columns, page breaks and the position of the total were read from the printer file and IBM defaults. They were not compared with a real printout.
