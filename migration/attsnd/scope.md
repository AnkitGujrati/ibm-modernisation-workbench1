# Leave and WFH days to HR: scope

## Purpose
Each working evening a scheduled job compares the leave and work-from-home days with what was sent before. It puts one message on a data queue for the HR system for every day that is new, changed or deleted, and records what was sent.

## Business flow
1. ATTENT (set `attendance`, menu ATTMNU option 1) writes, changes and deletes the days in ATDAY.
2. Job ATTSND runs Monday to Friday at 20:00. It calls CL program ATTSNDC, which adds library ATTDTA to the library list and calls ATTSND.
3. ATTSND reads every ATDAY row, in order of employee and date, and looks up the same day in ATSENT (lines 24 to 53). A day that was never sent, or was cancelled, gives a `Process` message; a day whose type or reason differs gives `Change`; an unchanged day gives nothing.
4. ATTSND then reads ATSENT (lines 55 to 68). A day marked `S` that is no longer in ATDAY gives a `Cancel` message and becomes `X`.
5. Each message goes to data queue ATHRQ (line 110). ATSENT keeps the last type, reason, status, message count and date.
6. ATTSNDC reports `Messages sent to HR:` and the number. **What happens after the queue is not in the repository** (gap 1).

Only the state at 20:00 counts: a day entered and deleted again before the job runs is never sent, and weekend entries wait until Monday.

## Programs
| Program | Role | What it does |
| --- | --- | --- |
| ATTSND | set | Compares ATDAY with ATSENT, builds and sends the messages; returns the number sent in PCOUNT, packed(5:0) |

It uses no helper of this repository. It calls the IBM program QSNDDTAQ (send to a data queue).

| CL program | What it does |
| --- | --- |
| `qclsrc/ATTSNDC.clle` | Adds ATTDTA at the end of the library list, calls ATTSND, sends the count as a message |
| `qclsrc/ATTSCHED.clle` | Adds the scheduled job; run once |
| `qclsrc/ATTBLD.clle` | Creates the tables, the queue and the programs of the attendance application; an installation step |

## Tables
| Table | Key | Used by this flow | Filled by |
| --- | --- | --- | --- |
| ATDAY | ADEMPN + ADDATE, unique | Read by ATTSND | ATTENT, outside the flow; sample rows from `qsqlsrc/ATTDATA.sql` |
| ATSENT | ASEMPN + ASDATE, unique | Read, written and updated by ATTSND; no row is ever deleted | ATTSND only |

ATSENT has no sample rows. With an empty ATSENT, the first run sends every ATDAY row as `Process`.

## Queue
| Item | Value | Source |
| --- | --- | --- |
| Name | ATHRQ, created in ATTDTA; found through `*LIBL` | ATTBLD line 8; ATTSND lines 7 and 8 |
| Maximum length | 500 | ATTBLD line 8 |
| Order, sender ID, force to disk | Not given, so the command defaults apply | ATTBLD lines 8 and 9 |
| Direction | Send only; no program in the repository receives from it | analyzer |

## Message
One queue entry for each day, one line of text without line breaks and without an XML declaration (ATTSND lines 82 to 109). Shown here on several lines only for reading:

```
<ProcessAttendance>
<ApplicationArea><Sender>ATTAPP</Sender><CreationDateTime>1231-20-26T20:00:00</CreationDateTime><BODID>0001001-20260414-00001</BODID></ApplicationArea>
<DataArea><Process/><Attendance><EmployeeID>0001001</EmployeeID><Date>2026-04-14</Date><Type>WFH</Type><Reason>Work from home</Reason></Attendance></DataArea>
</ProcessAttendance>
```

| Part | Content |
| --- | --- |
| Verb | `Process`, `Change` or `Cancel`, in the first tag, the empty tag in DataArea and the last tag |
| CreationDateTime | Job date, `T`, time of sending; no time zone. Shown as the program text gives it, month and day in the wrong place (gap 3) |
| BODID | Employee (7 digits), date yyyymmdd, message count of that day (5 digits), with hyphens |
| EmployeeID | 7 digits with leading zeros |
| Date | The leave or WFH day, yyyy-mm-dd |
| Type | `LEAVE` for `L`; `WFH` for anything else |
| Reason | Trimmed; `<Reason></Reason>` when blank. Not escaped (gap 4), readable (gap 5) |

A `Cancel` carries the type and reason last sent. The longest possible message is 366 characters, so 500 is enough. ATTENDANCE-README.md (line 15) says the form is only an example in the style of STAR, not an official STAR message.

## Screens and reports
None.

## How each program starts
| Program | Started by |
| --- | --- |
| ATTSND | ATTSNDC line 7 |
| ATTSNDC | Scheduled job ATTSND, Monday to Friday 20:00 (ATTSCHED lines 3 to 5) |
| ATTSCHED | By hand, once; ATTENDANCE-README.md does not list this step (gap 6) |

No menu option, command, NITEJOB step or MTHEND step starts any of them.

## Gaps
The receiving side
1. **The HR system is unknown.** The repository has no receiver, no name of the system, and no schema or agreement on the message. Find out: which system reads ATHRQ and how, whether it accepts exactly this form, the text encoding it expects, and whether it knows these employee numbers.
2. **No answer comes back.** ATSENT `S` only means "put on the queue". Find out: how a rejected or lost message is noticed and sent again, whether order matters, and what the receiver does with the same BODID twice. That can happen: the message goes out before ATSENT is saved (lines 45 to 50, 63 and 64), so a failure in between sends it again in the next run.

Behaviour that needs a decision
3. **The creation date is probably wrong.** ATTSND uses `*DATE` as yyyymmdd (lines 22, 75 and 84 to 88) but has no `DATEDIT(*YMD)`, unlike the other six programs that use `*DATE`. RPG then gives month-day-year: 31 December 2026 becomes `1231-20-26` in CreationDateTime and 12312026 in ASLAST. The `Date` of the leave day is not affected. The emulator follows the same rule: with job date 20261231 it also gives `1231-20-26` and 12312026, so **a comparison shows this**. It is not proof of what a real IBM i does. Find out: what a real message or ASLAST value looks like there, and whether Java must repeat or correct it (ATTSND-R14).
4. **The reason is not escaped.** A reason with `&` or `<` gives invalid XML (line 106); ATTENT accepts any text. Find out: whether this occurs, and whether Java should escape it (ATTSND-R17). Days already sent with such a sign are not sent again by themselves.
5. **Reasons can be sensitive.** The sample data has `Sick`, and the reason leaves the application. Find out: whether HR needs it (ATTSND-R26) and who can read the queue.

Not in the repository
6. **Whether the job is active, and how it runs.** ATTSNDC adds ATTDTA itself, but the job must find ATTSNDC first, and its call names no library (ATTSCHED line 3). Find out: whether the schedule entry exists, its user and library list.
7. **Failures.** Neither program handles errors (missing or full queue, locked row), and the count goes only to a job message. In a batch job an unhandled error normally makes the system ask the operator, and the job waits for the answer; it can then keep a row lock in ATSENT and hold up its job queue, including the next run. The settings that decide this (how questions are answered, the job queue) are not in the repository. Find out: these settings, and who watches the job.
8. **Proof that it has run.** ATTENDANCE-README.md (line 4) says the programs have not been compiled on an IBM i; no real message is kept here. Find out: whether ATSENT already holds real rows. If so, Java must continue with them, or every day is sent again as `Process`.
9. **Users of ATSENT.** No other program reads it. Find out: whether anyone checks it by query.

## Build order
1. ATTSND

It calls no program or helper of this repository, so nothing has to be built before it. QSNDDTAQ is an IBM program: Java needs its own way to put a message on ATHRQ. The Java target names none (`migration/target.md`), so this must be chosen.

## Shared tables
| Table | Outside the flow | What must hold while RPG and Java both run |
| --- | --- | --- |
| ATDAY | Written by ATTENT (lines 87, 91, 99); read by ATTENT and ATTCNT, all of set `attendance` | One table, in ATTDTA, for every version. The flow only reads it. |
| ATSENT | No program found | One owner at a time: the version that sends. See below. |

**The attendance Java.** `java/attendance` is a finished set and has code that writes ATDAY (`JdbcAttendanceDayRepository`). Only its tests use that code, on H2; its command line works on CSV files. In the repository, therefore, nothing yet makes the Java write the real ATDAY.
- ATTSND sees only the table, so ATTENT and ATTSND can go live in either order. Days entered in Java must reach ATTDTA/ATDAY before 20:00 to be sent that evening.
- Both versions save each day separately (ATTENT-R14, decision `keep`). A run during an entry sends the days saved so far; the rest follow in the next run.
- The Java sender must read only committed ATDAY rows. The attendance Java counts with uncommitted read (`SqlDialect`, `WITH UR`); copied here, that could send a day that is then rolled back.

**Locking.** ATTSND opens ATDAY for input only and takes no lock. It opens ATSENT for update (line 4), so each row found by the chain (line 27) or read (lines 56 and 67) is locked until it is updated or the next row is read, also when nothing is sent. A row locked elsewhere can interrupt the run, because there is no error handling (gap 7).

**Number range.** ASCNT, the message count of a day, is the last part of the BODID. Java must continue it from the existing row.

**Codes.** ASSTAT is `S` or `X`. ASTYPE and ASREAS must hold the values exactly as in ATDAY, not `LEAVE` or an escaped reason; otherwise the day differs every evening and `Change` is sent every time. Compare without trailing blanks.

## Boundary with the HR system
The set ends at ATHRQ. What crosses it is the text of the message; the count and the job message stay inside.
- The receiver cannot tell which version sent a message: both use sender `ATTAPP`. Queue name, form, BODID and text encoding must stay the same unless HR agrees to a change. The encoding in use is not in the repository (gap 1).
- A message on the queue cannot be called back by a rollback or by restoring ATSENT.

**If both versions could send:**

| Situation | Result |
| --- | --- |
| Same ATSENT, one after the other | The second finds nothing to send, so this compares nothing |
| Same ATSENT, at the same time | A new day that both handle at the same moment is sent twice with the same BODID; the second write then breaks the unique key, an unhandled error in that run (gap 7) |
| Own ATSENT for Java, same queue | HR gets every change twice; with an empty ATSENT, Java sends every day again as `Process` |

So only one version may send to ATHRQ. To compare, run Java on copies of ATDAY and ATSENT taken together just before the RPG run, and send to a test queue or file. Compare messages and ATSENT rows, except the time of sending. The creation date and ASLAST are compared too: with answer (a) of ATTSND-R14 they must be equal, with (b) Java must show the approved correction.

## Shared helpers
None. No RPG helper copy has to stay because of this flow.

## Transactions
The analyzer lists no program that writes several tables without commit, because it does not count the queue. One group belongs together:

| Group | Today | After a failure in between |
| --- | --- | --- |
| One day: the message (line 110) and its ATSENT row (line 47, 49 or 64) | Message first, no commit | HR has the message, ATSENT does not know it |

The next run normally repeats the message with the same BODID. If ATDAY changes before that run, it goes wrong:
- **New day sent, then deleted:** ATSENT has no row, so no `Cancel` is ever sent and HR keeps the day.
- **Cancelled day entered again and sent, then deleted:** the row still says `X`, so no `Cancel` follows and HR keeps the day.
- **Day sent, then changed:** the new content goes out under the BODID already used. A receiver that ignores repeated BODIDs misses it.
- **Change sent, then changed back:** ATSENT equals the day, so nothing is sent and HR keeps the wrong content.
- **Cancel sent, then the day entered again with other content:** a `Change` goes out, under the BODID of the `Cancel`, for a day that HR has cancelled.
- **Cancel sent, then the same day entered again:** ATSENT still says `S` with the same values, so nothing is sent and HR has no day.

For Java:
- QSNDDTAQ is not part of a database transaction, so a `UnitOfWork` cannot cover the queue. Use one `UnitOfWork` per day, never one for the whole run: a rollback of the run would send everything again.
- The order depends on the answer to ATTSND-R21:
  - **(a) As now:** send, then save the ATSENT row. Saving first, without more, would lose a message without a trace.
  - **(b) Save first:** a new table keeps the messages, because ATSENT has no field for them. The ATSENT row and the message, marked as not yet sent, are saved in one `UnitOfWork`; then the message is put on the queue; then it is marked as sent. A run first sends what is not yet marked, in order and unchanged (same BODID, same creation time), counts it in its own total, and then compares the days. A stop between the queue and the mark sends the same message twice.
- **Only one run at a time**, with (a) as well as (b). For (b) this is essential: a run cannot tell messages left by a broken run from those of a run that is still busy. A second run must end without sending. The guard must be released when a run breaks off.
- With (b), the layout of the new table and how long sent messages are kept in it are still open. The messages contain the reason, unless ATTSND-R26 is answered (b).
- Database transactions need journaling: for ATSENT, and with (b) also for the new table. ATTBLD does not start journaling. Check it on the IBM i.

## Cut-over
**No call has to be removed from MAINMNU, NITEJOB, MTHEND or ATTMNU.** The way in is the job schedule.

| Remove or redirect | Where |
| --- | --- |
| Scheduled job ATTSND, Monday to Friday 20:00 | The entry on the IBM i, created by ATTSCHED lines 3 to 5 |
| The call to ATTSND | ATTSNDC line 7 |

1. Let the last RPG run finish and check that it ended normally. Then hold the scheduled job.
2. Give ATSENT to Java **with its rows**. Do not empty it or start a new one. ASLAST in these rows is probably in the order month, day, year (12312026): take it over as a plain number, never convert it to a date or test it. A row keeps its value until the next message about that day. With answer (a) of ATTSND-R14 Java also writes the old order.
3. Start Java. If no day changed since the last RPG run, the first run must send nothing; anything else is a fault. Test this on copies first.
4. Schedule Java, with a guard against two runs at once. The RPG has none. Java needs the guard with either answer to ATTSND-R21.

- **Do not run ATTSCHED again.** It would add the job a second time, and then two versions or two RPG runs can send at 20:00.
- Holding the job does not stop someone from calling ATTSND or ATTSNDC directly. Whether to restrict them is a decision for a person.
- **Going back:** stop Java, then release the RPG job on the same ATSENT. This works only if Java kept the codes and values above. With answer (b) of ATTSND-R21, first let Java send all messages that are not yet marked as sent: the RPG does not know the new table and would never send them. No program tests ASLAST, so another date there does no harm to ATTSND.
- **Going back with answer (b) of ATTSND-R26:** the RPG compares the reason again and always sends it. It would send a `Change` with the readable reason for every day whose reason in ATDAY differs from ATSENT. Before releasing the RPG job, set ASREAS equal to ADREAS for every day with status `S` that is still in ATDAY and whose type is unchanged. That prevents this wave, but every later RPG message still contains the reason, so a person must first agree to that or have the RPG changed.
- **Not decided:** how Java is scheduled, how it reaches the queue, and who sees the count or a failure (gap 7).
- **Before the switch:** settle gaps 1, 3, 4, 5, 7 and 8. The emulator shows the messages, including the date of gap 3, but not a real queue, locks or how a real job reacts to an error.
