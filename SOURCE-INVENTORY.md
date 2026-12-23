# Source inventory

A made-up order management application for practising an RPG IV to Java migration.
It has not been compiled on an IBM i.

| Folder | Contents | Members |
| --- | --- | --- |
| Main folder and qrpglesrc | RPG IV programs | 51 |
| qddssrc | Tables (.pf), access paths (.lf), screens (.dspf), reports (.prtf) | 57 |
| qclsrc | CL programs, including the job schedule | 8 |
| qcmdsrc | Commands | 3 |
| qcpysrc | Copy member with shared prototypes | 1 |
| qsqlsrc | Trigger and data area | 2 |

## Where the work starts

| Start | Runs | When |
| --- | --- | --- |
| STRORDAPP | MAINMNU | A user signs on |
| NITEJOBC | NITEJOB | Monday to Friday 22:00 |
| MTHENDC | MTHEND | First day of the month 04:00 |
| APPAYC | APPAY | Friday 18:00 |
| Command RCVPO, RCVPOC | PORCV | Goods arrive |
| Command TRFSTK, TRFSTKC | INVTRF | Stock is moved |
| Command CHGITMPRC, CHGPRCC | ITMPRC | Prices change |

## Order of creation

1. Library ORDDTA, then the .pf files, then the .lf files
2. The .dspf and .prtf files, then the data area and the trigger
3. RPG programs, CL programs, commands
4. Call ADDSCHED once

ITEMMAST must be journaled, because ITMPRC uses commit and rollback.
