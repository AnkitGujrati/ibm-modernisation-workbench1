# Leave and WFH days, April to December 2026

Shows how many leave and work-from-home days each person took. The 10 people and their days are made up.
The programs have not been compiled on an IBM i.

| Program | What it does | Screen or report | Tables |
| --- | --- | --- | --- |
| ATTMNU | Menu | ATTMNUD | - |
| ATTENT | Enter, change or delete days | ATTENTD | ATEMP, ATDAY |
| ATTINQ | Who took how many days; option 5 shows the months | ATTINQD | ATEMP |
| ATTCNT | Counts the days of one person; called by ATTINQ and ATTRPT | - | ATDAY |
| ATTRPT | Prints everyone, their months and the totals | ATTPRT | ATEMP |
| ATTSND | Sends new, changed and deleted days to the HR system, one message each on data queue ATHRQ; job ATTSND, Mon to Fri at 20:00 | - | ATDAY, ATSENT |

The messages have the shape of a STAR business object document (an application area, and a data area with a verb and a noun). STAR itself has standards for car dealers; attendance is not one of them, so this is an example in that style and not an official STAR message.

ATTCNT and ATTRPT are fixed-format RPG IV, the other three are free-format.

## Rules

- One record per person per day: L = leave, W = WFH. Only whole days.
- Saturdays and Sundays are skipped when days are entered. Public holidays are not known to the program.
- Entering a day that already exists replaces it.
- There is no screen to add people; add them to ATEMP.

## Install on an IBM i

1. `CRTLIB ATTDTA`
2. `CRTSRCPF FILE(ATTDTA/QDDSSRC) RCDLEN(112)`, and the same for QRPGLESRC and QCLSRC.
3. Copy each source file into the member of the same name, for example with Code for IBM i or CPYFRMSTMF. Set the member types PF, DSPF, PRTF, RPGLE and CLLE.
4. `CRTBNDCL PGM(ATTDTA/ATTBLD) SRCFILE(ATTDTA/QCLSRC)`, then `CALL ATTDTA/ATTBLD`
5. Run `qsqlsrc/ATTDATA.sql`, for example in Run SQL Scripts.
6. `CALL ATTDTA/STRATT`
