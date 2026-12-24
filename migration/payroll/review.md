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
