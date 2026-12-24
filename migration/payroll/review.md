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
