# Ledger and sales: scope

## Purpose
At month-end the set adds up the ledger transactions of the previous month into a balance per account and prints a trial balance, with a warning when debit and credit differ. It also calculates each salesperson's commission on invoiced orders and rebuilds a sales summary by region and item class.

## Business flow
The set holds two separate flows. They share the period (yyyymm), the month-end run and the error log, but no business table.

**Ledger**
1. GLPOST writes GLTRAN during the month, for payroll, purchasing, customers and orders. GLPOST is a shared helper outside this set.
2. GLSUM sets the period's GLBAL balances to zero, reads all of GLTRAN and adds the rows of the period to GLBAL.
3. GLTRIAL prints the GLBAL rows of the period that are not zero, with the account name from GLACCT. If debit and credit differ, it calls ERRLOGR with code `OOB`, which writes ERRLOG and messages the system operator. **No program fills GLACCT** (gap 1).

**Sales**
1. Orders reach status `I` (invoiced) through ORDINV, in the orders set.
2. SLSCOM reads each salesperson in SLSMAST, adds up their invoiced orders of the period, prints the commission and adds it to SMYTD. **No program adds salespeople** (gap 2).
3. SLSSUM deletes the period's SLSSUMF rows and inserts new ones from ORDHDR, ORDDTL, CUSTMAST and ITEMMAST. **No program reads SLSSUMF** (gap 4).

The last outputs are the trial balance, the commission report, SMYTD and SLSSUMF.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| GLSUM | set | Rebuilds the ledger balances of a period from the transactions |
| GLTRIAL | set | Prints the trial balance of a period; warns when it is out of balance |
| SLSCOM | set | Prints the commission per salesperson and adds it to the yearly total |
| SLSSUM | set | Rebuilds the sales summary of a period with SQL |
| ERRLOGR | shared helper | Writes one error record and messages the operator for codes `OOB` and `RUN`; called by GLTRIAL and SLSSUM |

GLSUM and GLTRIAL are fixed-format; the others are free-format. ERRLOGR calls the IBM program QCMDEXC to send its message.

## Tables
| Table | Key | Used by this set | Filled by |
| --- | --- | --- | --- |
| GLTRAN | none | Read by GLSUM | GLPOST, called by PAYREG, ORDINV, ARPAYP, APMTCH, APPAY and PORCV |
| GLBAL | GBACCT + GBPERD, unique | Read, written and updated by GLSUM; read by GLTRIAL | GLSUM |
| GLACCT | GAACCT, unique | Read by GLTRIAL | No program (gap 1) |
| SLSMAST | SMSLSP, unique | Read and updated by SLSCOM | No program inserts (gap 2) |
| ORDHDR | OHORDN, unique | Read by SLSCOM through ORDHDRL2 (by salesperson and order) and by SLSSUM | ORDIMP inserts; ORDINV sets status `I` |
| ORDDTL | ODORDN + ODLINE, unique | Read by SLSSUM | ORDIMP inserts; ORDSHP sets the shipped quantity |
| CUSTMAST | CMCUST, unique | Read by SLSSUM for the region | No program inserts (gap 3); CUSTMNT only changes existing rows |
| ITEMMAST | IMITEM, unique | Read by SLSSUM for the item class | ITMMNT |
| SLSSUMF | SSPERD + SSREGN + SSCLAS, unique | Deleted and inserted by SLSSUM | SLSSUM |
| ERRLOG | none | Written by ERRLOGR | ERRLOGR |

The analyzer lists GLACCT, SLSMAST and CUSTMAST under `readButNeverInserted`.

## Already covered by payroll
| Object | In payroll | Still missing for this set |
| --- | --- | --- |
| GLPOST | Rules GLPOST-R01 to R06, all decided "keep"; Java `LedgerPostingService` with tests | Nothing. This set does not call it, but depends on what it writes |
| GLTRAN | `LedgerTransaction`, `LedgerTransactionRepository`, table in `schema.sql` | The repository can only add rows. GLSUM needs to read them |
| GLACCT | `LedgerAccount`, `LedgerAccountRepository.find`, table in `schema.sql` | Nothing found: GLTRIAL needs the same lookup by account number |

There are no rules or Java yet for the four programs, for ERRLOGR, or for the tables GLBAL, SLSMAST, SLSSUMF, ORDHDR, ORDDTL, CUSTMAST, ITEMMAST and ERRLOG. The existing Java is in the project `java/payroll`; whether to share or copy it is a design decision.

## Screens and reports
| Object | Type | Used by | Formats |
| --- | --- | --- | --- |
| TBRPT | Report | GLTRIAL | TBHDR, TBLIN, TBTOT |
| COMRPT | Report | SLSCOM | COMHDR, COMLIN |

The set has no screens. GLSUM and SLSSUM print nothing. Neither report shows the period, only the print date.

## How each program starts
| Program | Started by |
| --- | --- |
| GLSUM | MTHEND line 42 |
| GLTRIAL | MTHEND line 43 |
| SLSCOM | MTHEND line 44 |
| SLSSUM | MTHEND line 45 |
| ERRLOGR | GLTRIAL line 34; SLSSUM lines 38 and 40 |

- MTHEND is started by CL program MTHENDC, scheduled on the first day of each month at 04:00 (ADDSCHED).
- MTHEND always passes the month before the current date (lines 34 and 35). No menu option or command starts any of the four programs.

## Gaps
Missing sources
1. **Ledger accounts.** No program inserts or changes GLACCT, and the repository has no data. GLTRIAL prints `NOT ON FILE` for a missing account and carries on. Find out: who maintains the accounts, and whether suspense account 999999 has a name there. (Same as payroll gap 3.)
2. **Salespeople.** No program inserts SLSMAST rows or changes the name or commission percent (SMRATE). Find out: who maintains them and with what tool.
3. **Customers' region and salesperson.** No program inserts CUSTMAST rows, and none sets the region (CMREGN) or salesperson (CMSLSP). SLSSUM groups by the region; ORDIMP copies the salesperson to the order. Find out: where they come from.

Missing steps
4. **Use of the sales summary.** SLSSUMF is written, but nothing in the repository reads it. Find out: who uses it (a query, a spreadsheet, another system), or whether it can go.
5. **Reset of the yearly commission.** SMYTD is described as "Commission this year", but no program sets it to zero, and no program or report in the repository shows it. Find out: who resets it and when, given that the December run takes place on 1 January.
6. **Paying the commission.** No payment, payroll entry or ledger posting follows from SLSCOM. Find out: how commission is paid and booked.
7. **Balances carried forward.** GLBAL holds only the movements of each month; there is no opening balance, year-end closing or lock on a closed period. Find out: whether another system does this.
8. **Suspense account.** GLPOST sends unknown or closed accounts to 999999, and no program clears it. The trial balance still balances. Find out: who checks and corrects that account.

Behaviour that needs a decision
9. **Orders invoiced after month-end.** SLSCOM (line 50) and SLSSUM (line 33) select on the order date, not the invoice date. An order placed in one month but not yet invoiced when that month closes is skipped, and the next month's run skips it too. Such sales never earn commission or reach the summary unless the old period is run again. Find out: whether this is known and corrected by hand.
10. **Running a period twice.** GLSUM and SLSSUM rebuild their results, but SLSCOM adds the commission to SMYTD again. Find out: whether reruns happen and how SMYTD is corrected.
11. **Late ledger postings.** GLPOST uses the job date, so rows should not arrive later for a closed month, but nothing prevents another tool from adding them. Find out: whether old periods are ever summarized again.
12. **Two sales amounts.** SLSCOM uses the order total (OHTOTL: list price less discount, set by ORDPRC). SLSSUM uses shipped quantity times line price (ODPRIC, set by ORDIMP), without that order discount. The two will not agree. Find out: which one is the official sales figure.
13. **Orders left out of the summary.** SLSSUM leaves out lines whose customer or item is missing, without a message. Find out: whether customers or items are ever deleted.
14. **A failed month-end step.** If a step before line 42 fails, MTHEND logs one error and none of the four programs run. MTHENDC still reports "Month end finished", because MTHEND handles the error itself. A rerun repeats all steps, and only within the same month gives the same period. Find out: how operators recover.

Not in the repository
15. **Real use.** SOURCE-INVENTORY.md says the application is made up and has not been compiled on an IBM i. There is no sample data or old report for this set, so there is no real output to compare Java with. Find out: whether any exists.
16. **Access.** No authority settings exist, so the repository does not show who may see commissions or run a period by hand.

## Build order
Called programs first, as the analyzer gives it:

1. ERRLOGR (shared helper)
2. GLSUM
3. SLSCOM
4. GLTRIAL (calls ERRLOGR)
5. SLSSUM (calls ERRLOGR)

- The set calls no program of another set. Only MTHEND calls the four programs.
- GLSUM and GLTRIAL do not call each other, but GLTRIAL reads the GLBAL rows that GLSUM writes. Test them as a pair.

### Run order in MTHEND
This is a different order from the build order, and Java must respect it.

| Lines | Step | Effect on this set |
| --- | --- | --- |
| 38 to 39 | ARPAYP, APMTCH | Post to GLTRAN with the job date. When MTHEND runs on day 1, these postings belong to the **new** month, not to the one being closed. |
| 40 to 41 | CUSTAGE, INVVAL | Write no table. No effect except that a failure stops the run. |
| 42 | GLSUM | Must finish before GLTRIAL. |
| 43 | GLTRIAL | Needs the GLBAL rows of line 42. |
| 44 | SLSCOM | Independent of lines 42 and 43. |
| 45 | SLSSUM | Independent of lines 42 to 44. |
| 46 | ORDPRG 730 | Deletes invoiced and cancelled orders older than 730 days. This cannot touch the previous month, but a rerun for a period that old would find no orders. |

An error that reaches MTHEND at any step skips all later steps (monitor, lines 37 to 49).

## Shared tables
"Outside" means programs that are not in this set. Writers outside the repository are unknown (gaps 1 to 3).

| Table | Outside this set | What must hold while RPG and Java both run |
| --- | --- | --- |
| GLTRAN | Written by GLPOST only, for PAYREG (payroll), ORDINV (orders), ARPAYP (customers), and APMTCH, APPAY and PORCV (purchasing) | GTDATE stays a number in yyyymmdd form, because GLSUM divides it by 100 (line 14). Debit is positive. The payroll Java `LedgerPostingService` keeps the sign and uses the job date. |
| GLACCT | Read by GLPOST | Read only here. GLTRIAL uses the name and ignores the status. |
| ORDHDR | Written by ORDIMP, ORDPRC, ORDRLS, ORDALC, ORDSHP, ORDINV, ORDCNL and ORDPRG (orders) | Status `I` means invoiced. OHDATE stays yyyymmdd. OHTOTL and OHSLSP keep their meaning. SLSCOM needs the order by salesperson (ORDHDRL2). |
| ORDDTL | Written by ORDIMP, ORDALC, ORDSHP and ORDPRG (orders) | ODQSHP is the shipped quantity and ODPRIC the unit price. |
| CUSTMAST | Written by CUSTBAL (orders), CUSTMNT and ARDUNN (customers) | Read only here, for CMREGN. None of these writers sets the region. |
| ITEMMAST | Written by ITMMNT and ITMPRC (stock) | Read only here, for IMCLAS. ITMMNT can change the class, so rebuilding an old period can move its sales to another class. Trigger ITMPRCTRG reacts only to price updates, so this set never fires it. |
| ERRLOG | Written through ERRLOGR by CUSTBAL, ITMPRC, MTHEND, NITEJOB and ORDIMP | Same row layout. Codes used by this set: `OOB` (GLTRIAL), `NON` and `SQL` (SLSSUM). |
| GLBAL, SLSMAST, SLSSUMF | No program found | Only one version, RPG or Java, may write each of them for a given run. |

**Payroll:** the only business link is GLTRAN, through PAYREG and GLPOST. The set reads no payroll table.

**Stock:** the only link is ITEMMAST. The set reads no stock balance or stock movement.

**Locking**
- GLSUM locks GLBAL rows one at a time, including rows of other periods while it clears (lines 31 to 41). SLSCOM keeps one SLSMAST row locked while it adds up that person's orders (lines 19 to 33).
- The set reads all tables of other sets without update locks. Java must not use `SELECT ... FOR UPDATE` on them.
- CUSTMNT and ITMMNT keep a customer or item locked while their screen is open (CUSTMNT lines 32 to 40, ITMMNT lines 21 to 31). SLSSUM runs with `commit = *none` (line 18). A Java read at a stricter isolation level might wait for a screen left open overnight. Check this on Db2 for i.

**Jobs that can overlap**
- NITEJOB starts at 22:00 Monday to Friday and MTHEND at 04:00 on day 1. Nothing in the repository makes MTHEND wait for NITEJOB.
- If NITEJOB is still running at 04:00, ORDINV can still invoice orders and post to the old month, because GLPOST uses the job date. GLSUM, SLSCOM and SLSSUM can then miss them or see only part of an invoice.
- GLPOST and ERRLOGR return without setting LR, so their files can stay open and rows may reach GLTRAN or ERRLOG late. Verify on the IBM i.

**Number ranges:** none. The set does not call GETNUM or use NUMCTL, and does not read the reference in GTREF.

## Shared helpers
| Helper | RPG programs outside the set that still need it | Sets |
| --- | --- | --- |
| ERRLOGR | CUSTBAL, ORDIMP | orders |
| ERRLOGR | ITMPRC | stock |
| ERRLOGR | MTHEND, NITEJOB | drivers |

- The RPG copy of ERRLOGR stays until all five have moved. Until then, a change to one copy must also be made in the other.
- ERRLOGR also messages the operator for `OOB` and `RUN` through QCMDEXC. The repository does not show how Java would send that message. That needs a decision.
- GLPOST is not called by this set, but its RPG copy must keep filling GLTRAN for the sets that have not moved.

## Transactions
No program of this set uses commit or rollback; SLSSUM switches it off (line 18). The analyzer lists none that writes several tables without commit, because each writes one table. These groups still belong together:

| Group | Table | What a failure halfway leaves today |
| --- | --- | --- |
| GLSUM, clear and rebuild of one period (lines 10 to 28) | GLBAL | Balances at zero or partly added up. A rerun repairs it. |
| SLSCOM, all salespeople of one period (lines 18 to 35) | SLSMAST | Some people have the commission in SMYTD and others do not. A rerun adds it **again** for the first group. |
| SLSSUM, delete and insert of one period (lines 23 and 25) | SLSSUMF | The old summary is gone and the new one is missing, or possibly partial. SLSSUM logs `SQL` and returns normally, so MTHEND carries on, and ERRLOGR does not message the operator for that code. The result of the delete is not checked. A rerun repairs it. |

- **Rerun of MTHEND:** if ORDPRG on line 46 fails, commission is already added. Running MTHEND again in the same month adds it twice.
- **For Java:** make each row of the table one `UnitOfWork`. The four programs together are not one transaction. Rolling back differs from the RPG, which keeps the part already done, so a person should confirm it. Whether Java should also refuse a second commission run for a period is a separate decision (gap 10).
- **ERRLOG** must be written outside the unit that is rolled back, or the error record disappears with it.
- **Journaling:** database transactions need GLBAL, SLSMAST and SLSSUMF to be journaled. SOURCE-INVENTORY.md names only ITEMMAST. Check this on the IBM i.

**Groups in other sets that show up here.** None of these uses commit:
- ORDINV writes ARINV, ORDHDR, CUSTMAST (through CUSTBAL) and up to three GLTRAN rows (lines 38 to 44). A failure after line 40 leaves an order that counts as a sale but is missing from the ledger.
- PAYREG, ARPAYP, APMTCH, APPAY and PORCV each post two or three GLTRAN rows that must balance. A missing row makes GLTRIAL report `OOB`.
- ORDPRG deletes the lines before the header (lines 32 and 42). A failure between them leaves an invoiced order that SLSCOM would count and SLSSUM would not, but only for orders older than 730 days.

## Cut-over
MTHEND is the only driver that calls this set. MAINMNU, NITEJOB, the CL programs and the commands need no change.

| Remove or redirect in MTHEND | Line | Prototype |
| --- | --- | --- |
| GLSUM | 42 | 9 to 11 |
| GLTRIAL | 43 | 12 to 14 |
| SLSCOM | 44 | 15 to 17 |
| SLSSUM | 45 | 18 to 20 |

- **Keep** variable `period` (lines 30, 34 and 35), because the error message on line 48 uses it. Keep the ERRLOGR prototype and call.
- **Two parts can switch separately:** GLSUM with GLTRIAL, and SLSCOM and SLSSUM. GLSUM and GLTRIAL should move together.
- **How Java starts is not in the repository.** Either MTHEND calls it at the same place, or it runs as a separate job. That needs a decision.
- **If it is a separate job:** it needs its own period (the previous month), its own error handling, and a rule for what happens when MTHEND fails. It should run after the last NITEJOB of the old month and before the next one. That next run can invoice orders dated in the old month, which would change the commission and the sales summary.
- **Comparing RPG and Java:** use copies of the tables taken at the same moment. Never run SLSCOM in both versions on the live SLSMAST, because SMYTD would be doubled.
- **Timing:** switch between two month-end runs. Settle the yearly reset of SMYTD (gap 5) first, above all if the switch is near the December run on 1 January.
- **Before the switch:** check that SMYTD is right and that the last closed period balances. GLTRIAL shows the balance; no program checks SMYTD.
- **After the switch:** lock or remove the RPG programs, so that nobody runs SLSCOM a second time by hand. Reports TBRPT and COMRPT need a printed layout in Java, which `migration/target.md` leaves for later.
