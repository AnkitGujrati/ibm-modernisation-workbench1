# Ledger: independent review of the rules

Independent review by the equivalence-reviewer. This was a reading review, with one emulator run of GLSUM. Nothing was run on an IBM i, and no repository file was changed.

## Round 1

**Verdict: REJECT**

I found no wrong calculation, comparison limit or order of updates, and nothing rated high. The rejection rests on six medium points:
- two questions to the owner are missing (1, 2)
- one question gives a wrong cause (3)
- one run-time behaviour is stated as certain although it needs an IBM i (4)
- late or lost buffered rows are not mentioned (5)
- one partial-failure case is incomplete (6)

All six can be fixed in the text of `rules.json`.

| # | Severity | Rule | RPG lines | What differs or is missing | Input that shows it |
| --- | --- | --- | --- | --- | --- |
| 1 | Medium | GLSUM-R02 (or R06): question missing | GLSUM 11-15, 27; GLPOST 22; ADDSCHED 3-8; MTHEND 34-35, 42 | GLPOST uses the job date (`*DATE`). A NITEJOB started at 22:00 on the last day and still running after 04:00 keeps posting to the old month after GLSUM has read GLTRAN. MTHEND sums each month only once, so those rows never reach GLBAL, and nothing reports it. GLSUM can also read only part of an invoice. `scope.md` describes this (gap 11, "Jobs that can overlap"), but no rule asks the owner. SLSCOM-R02 and SLSSUM-R01 do ask the matching question for orders. | MTHEND runs on 1 December at 04:00. At 04:30 ORDINV posts 120000 +100.00 and 400000 -100.00 with GTDATE 20261130. GLBAL 202611 lacks both. If GLSUM reads between the two postings, GLTRIAL reports OOB. |
| 2 | Medium | GLSUM-R03/R04, GLTRIAL-R01: statement and question missing | GLSUM 14-24, 32-38; GLTRIAL 13-14 | GBAMT holds only the movements of the month. There is no opening balance and nothing is carried forward. The rules call it "the balance" and never say this. A trial balance normally shows cumulative balances, so the owner must confirm what is meant. It appears only as `scope.md` gap 7. | October: 120000 +100.00 and 400000 -100.00. November: no postings. The trial balance for 202611 prints no accounts and zero totals, although 120000 still has 100.00 open. |
| 3 | Medium | SLSSUM-R04: question gives the wrong cause | SLSSUM 27; SLSCOM 51; ORDPRC (CALCTOT, DISCNT); ORDIMP 89, 95; PRCCALC 26-43 | The question says the two figures differ because the summary leaves out the order discount, and that they "will not agree". The price basis also differs. OHTOTL is ordered quantity x **list price** (IMPRICE) at pricing time, less the order discount. ODPRIC is the **customer price** from PRCCALC: type discount, quantity break and minimum price already applied. The summary can therefore be lower as well as higher, and for simple orders the two are equal. For the owner: ORDINV line 55 posts OHTOTL to sales account 400000, so the ledger uses the same amount as the commission. | List price 10.00, quantity 100, customer type not W, no PRCTBL row, cost low enough. ODPRIC = 9.70, so SSAMT = 970.00. OHTOTL = 1000.00. With quantity 10, both are 100.00. |
| 4 | Medium | GLSUM-R06, SLSCOM-R06, SLSCOM-R11, GLTRIAL-R09: claimed as certain | GLSUM 21, 24, 37; SLSCOM 3, 24, 26, 32-33, 51; MTHEND 3, 37-49 | The rules say an error "stops the program" and that MTHEND then skips the later steps. None of these programs handles errors, and each runs in a different activation group from MTHEND (SLSCOM `*new`; GLSUM and GLTRIAL by the compile default). An unhandled error can first send an inquiry message. In batch the job may then **wait for an operator's answer**, with the current row still locked, before MTHEND's `on-error` gets control. This depends on the job's inquiry reply setting, the system reply list and the compile options, none of which are in the repository. Mark it "to verify on the IBM i". | A salesperson with sales 100,000,000.00 at 5.00%: 5,000,000.00 + 4,997,500.00 = 9,997,500.00 still fits. At 6.00% the total is 11,997,000.00, above 9,999,999.99, so the run fails at line 26 with that SLSMAST row locked. |
| 5 | Medium | ERRLOGR-R01, GLSUM-R02: buffering not mentioned | ERRLOGR 5, 25, 38; GLPOST 4, 26, 28; GLSUM 2, 11 | ERRLOGR-R01 says only that the file can stay open. ERRLOG and GLTRAN are written by output-only programs that return without LR, so rows may stay buffered. An error row can be seen late, or be lost if the job is killed, after the operator message has gone out. A write error may also show up later than at the WRITE, so "the error goes back to the caller" is not certain. GLSUM can miss GLTRAN rows still buffered in another job. The payroll rules (GLPOST-R06, AUDLOGR-R04) already carry this as "to verify on the IBM i". | PAYREG is run from the menu on the 30th and the session stays open. GLSUM runs at 04:00 in another job and may not see the payroll postings. |
| 6 | Medium | SLSSUM-R03: failure result incomplete | SLSSUM 18, 23, 25, 39 | For a duplicate key, the rule says only that the INSERT fails and is logged. With `commit = *none`, groups inserted before the duplicate may stay, and so may rows deleted before the DELETE failed. The month can then hold **a mix of old and new rows**. R06 and R09 mention a partial result, but only for a DELETE that worked. Add it here, marked "to verify on the IBM i", and extend the question. | Old rows E/A and W/A. The DELETE removes E/A, then fails because W/A is locked. The INSERT writes the new E/A, then fails on W/A with a duplicate key. The month now has new E/A and old W/A. |
| 7 | Low | SLSCOM-R02: question too absolute and understates the size | SLSCOM 50; NITEJOB 9-32 | "No commission is ever paid" leaves out a rerun of the old month, which would include the order but adds the whole month again (R10). "Paid" is also not shown: the repository has no payment step, so say "counted". This is normal rather than rare: NITEJOB moves an order one step per night, so orders from the last days of a month are usually not invoiced by day 1. | Order imported on Monday 30 November: priced that night, allocated Tuesday night, shipped Wednesday, invoiced Wednesday night, 2 December. MTHEND ran on 1 December. |
| 8 | Low | GLTRIAL-R05, SLSCOM-R08 | TBRPT.prtf 4-5; COMRPT.prtf 4-5 | "Print date" is imprecise. The DDS keyword `DATE` without a parameter gives the **job date**. ERRLOGR stores the system date, so the two can differ. The payroll review corrected the same point. | Job started 30 November at 23:55, report written at 00:05: the heading shows 30 November, ELDATE shows 1 December. |
| 9 | Low | GLTRIAL-R05, R07 | GLTRIAL 4, 22-25, 32; TBRPT.prtf | The rules do not say that the page length and overflow line are compile options missing from the repository. SLSCOM-R08 does say so for its report. With the usual defaults (66 lines, overflow at 60), a page holds 54 account lines (lines 7 to 60) and line 55 starts page 2. | 55 accounts with a balance: page 2 only with those defaults. |
| 10 | Low | ERRLOGR-R02: question | ERRLOGR 28-35 | "The new version cannot send the operator message in the same way" is not shown by the repository. `scope.md` says only that the way to do it is undecided. Write "it is not decided how the new version sends this message". | Any OOB from GLTRIAL. |

## Checked and found right

**Numbers**
- **Commission precision:** `sales * SMRATE / 100` has at most 6 decimals, so the intermediate result is exact and only the stored value is rounded.
- **Two half-adjusts:** I worked the example by hand. 50000.20 at 2.50% gives 1250.01 + 0.01 = 1250.02, against 1250.01 with one rounding. The limit is strictly above 50000.00.
- **Overflow:** fixed-format ADD and SUB drop high digits under the default TRUNCNBR(*YES), and the rules say the compile option is unknown. Free-format calculations fail with RNX0103. The limits for GBAMT, DEBIT, CREDIT, total, commission and SMYTD are right, including "more than 100 accounts" in GLTRIAL-R04.
- **SQL sums:** ODQSHP(7,0) x ODPRIC(9,2) is exact, and SUM uses at least 31 digits. The limits for SSQTY(9,0) and SSAMT(13,2) are right. Leaving the exact SQLCODE to the IBM i is correct.
- **NULLs:** no DDS table used here allows them, and GROUP BY gives no row for an empty selection, so the sums cannot be NULL.

**Control flow and failures**
- **SQLCODE:** both checks belong to the INSERT. The DELETE is unchecked, and its code 100 is overwritten.
- **Reruns:** GLSUM and SLSSUM rebuild; SLSCOM adds again; GLTRIAL repeats the OOB record and message.
- **After a failure:** the order "print line, then update SMYTD" and the states described for GLBAL and SLSMAST are right, apart from points 4 and 6.
- **Carried-over values:** GANAME is overwritten when the account is not found, GLSUM sets all three fields before the WRITE, and SLSCOM starts each person's total at 0.
- **Page overflow:** the heading is repeated only before an account line, never before the totals. SLSCOM never repeats it.

**Questions**
- Apart from the changes in points 3, 6, 7 and 10, the existing questions are real and correctly put.

**Tools**
- `check-rules ledger` passes: 37 rules, 26 of 26 decision and calculation lines covered. `rules.md` matches `rules.json`; I rendered it in a scratch copy.
- The emulator ran GLSUM on small tables. Balances of the month were cleared, an account without postings stayed at 0.00, other periods were unchanged, and new rows were created as the rules say.
- **For step 4 onwards:** the emulator cannot run GLTRIAL (`MOVEL` not supported) or SLSCOM (procedure parameters not supported). Those rules were checked by reading only. SLSSUM was not tried; it was also checked by reading only. Later comparisons with the RPG need the emulator extended or hand-worked results.

## Needed for ACCEPT

Correct points 1 to 6. Points 7 to 10 are wording and can go in the same change. Then render `rules.md` again and send it back for round 2.
