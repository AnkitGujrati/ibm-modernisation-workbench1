# Payroll: review of the rules

Independent review by the equivalence-reviewer. Reading review only; nothing was run on an IBM i.

## Round 1: REJECT

The pay, tax, rounding and posting calculations were found right. These points had to be corrected:

| # | Severity | Rule | RPG lines | What differed | Input that shows it |
| --- | --- | --- | --- | --- | --- |
| 1 | High | PAYCALC-R13 | PAYCALC 4, 24, 57, 58 | Only double payment was named. PAYHIST is output only and unkeyed, so its writes may be buffered: a crash can also leave a card marked paid with no pay record, and the employee is never paid | 10 cards, job killed after card 5: cards 1 to 5 are P without PAYHIST rows |
| 2 | Medium | PAYCALC-R01 | PAYCALC 13-14, PAYREG 13, 36-42, MAINMNU 68-70 | A wrong week that exists is paid and posted again; the question said a wrong week pays nobody | Week 202650 typed instead of 202651 after 202650 was posted |
| 3 | Medium | EMPMNT-R06, R07 | EMPMNT 44-47, 51 | A negative rate cannot be corrected here, and an unchanged negative rate blocks other changes too | Old rate -20.00, only the department changed: -20.00 > -24.00, refused |
| 4 | Medium | GLPOST-R06, AUDLOGR-R04, PAYREG-R11 | GLPOST 4, 26, 28, AUDLOGR 5, 21-22 | Rows may stay buffered while these programs stay loaded, so postings can be seen late or lost | Run payroll, leave the menu open, run GLSUM in another job |
| 5 | Low | PAYCALC-R03 | PAYCALC 17, 22 | The meaning of status L is not in the source; the question assumed "left" | Employee on leave with an approved card |
| 6 | Low | PAYCALC-R06 | PAYCALC 36 | Overtime is taken as entered and never checked against normal hours | 60 normal hours, 0 overtime |
| 7 | Low | PAYREG-R04 | PAYREG 43-44 | Totals restart only because the program ends with LR on | Two weeks run in one session |
| 8 | Low | EMPMNT-R07 | EMPMNT 53-57 | The "Employee updated" message is set after the audit call | Audit log not available |
| 9 | Low | PAYREG-R03 | PAYRPT.prtf | The heading date is the job date | Job running past midnight |

Points 1 and 4 rest on normal IBM i behaviour, not on the repository. Verify them on the system.

## Round 2: ACCEPT

All nine points are resolved. The author was right that an old rate of 0 does not block other changes (`0 > 0` is false); the first review had not separated that case. All 45 rules were read again.

ACCEPT means the rules describe the RPG faithfully. The 21 questions still need a person's answer.
