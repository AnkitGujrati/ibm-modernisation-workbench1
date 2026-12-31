# Review of the attendance rules

## Round 1: REJECT, for wording
No calculation, limit, message text, order of checks or update path in the 47 rules is wrong. Not run on an IBM i; findings 1 to 4 also rest on platform knowledge.

| # | Severity | Rule | What is wrong | Fix |
| --- | --- | --- | --- | --- |
| 1 | Medium | ATTINQ-R11 | States known behaviour as a doubt. READC returns the whole stored subfile record, output-only fields included, so option 5 on 1003 shows the months of 1003. Evidence: ATTINQ 83, 84, 88, 98, 106, 118, 131-132; ATTINQD 7-11, 56-57 | Title "Option 5 shows the months of the person on the chosen line"; say that READC returns PEMPN and PNAME; remove the fallback; keep only the question about a live version with real data; operating the screens is a test task |
| 2 | Medium | ATTENT-R07, R13 (also R09, R10) | No CHECK(LC) on ATTENTD 17 and 20, so typed letters become capitals: `l`, `Family` stores `L`, `FAMILY`. This is only a side remark now | State it in R13 and R07; ask whether the new version must keep turning reasons into capitals |
| 3 | Low | ATTINQ-R04 | "Options typed before F12 are ignored" is too broad: after Page Down the changed line is already stored and is probably still handled (needs 13 or more people) | Limit it to data typed since the screen was last sent; add the case to the IBM i test; add lines 52-53 |
| 4 | Low | ATTRPT-R08 | The total cannot fall on a page without a heading with the default page size | Say it can fall below the overflow line on the same page |
| 5 | Low | ATTINQ-R10 | Lines missing | Add 56-59, 61, 106 |
| 6 | Low | ATTENT-R05, ATTINQ-R02, ATTMNU-R04; ATTENT-R01, ATTRPT-R01 | The same question is asked more than once | Ask once and refer to it; keep the separate parts |
| 7 | Low | none | Display format is not recorded: months as 2026-04, zero counts as 0 (ATTPRT 5, 7, 18-32; ATTINQD 8-13, 43-45) | Add one short rule |

## Round 2: ACCEPT
All seven findings are closed. `check-rules attendance` passes: 48 rules, 46 of 46 decision and calculation lines.

- Low, open: the question on ATTRPT-R04 says that totals above 99,999 need more than 500 people. That holds for days entered through the screen. With weekend rows added outside the screen, 364 people would be enough.
- Not proven: nothing in this review was run on an IBM i. Still to try on the screens: option 5 on someone other than the last person, a reason typed in small letters, and option 5 then Page Down then F12 with 13 or more people.
- This is a review result, not the approval. A person approves the rules.
