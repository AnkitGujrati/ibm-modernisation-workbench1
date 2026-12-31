# Leave and WFH days to HR: review of the rules

Verdict: **ACCEPT** in the second round, by the equivalence-reviewer agent, on 2026-12-31, with six text corrections that were made afterwards. The first round was REJECT with four high findings.

| Round | What was found | Result |
| --- | --- | --- |
| 1, high | R21 (b) was incomplete (no place for the message, no mark, no transaction) and promised that HR is always right; R23 said that a second run does no harm | Corrected: extra table, one transaction, one run at a time, and a smaller promise |
| 1, high | R14 said that the emulator hides the wrong date | Corrected; the emulator now follows the date setting of the RPG |
| 1, medium | Nobody was asked whether HR should get the reason at all, such as SICK | New question R26 |
| 1, medium | A job with an error normally waits for the operator instead of stopping | Corrected, and named as a gap |
| 2, medium | A deletion during the run, old values of ASLAST, going back to RPG when reasons are not sent | Corrected |

Every state of a day was run with the RPG in the emulator, also with a stop right after the message was put on the queue.

## Not proven
- Nothing was compiled or run on an IBM i: the date order, row locks, the message to the operator, journaling and the queue rest on the source and on general IBM i behaviour.
- It is not known what the HR system does with a repeated number, an unreadable message or an empty reason.
