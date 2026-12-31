# Leave and WFH days to HR: final review

Verdict: **ACCEPT**, by the equivalence-reviewer agent, on 2026-12-31, on condition that the database tests pass on GitHub. They did, with H2, a test database (run 53008239000, all 112 tests). **Accepted is not the same as ready to go live:** see below.

| # | Severity | Finding | State |
| --- | --- | --- | --- |
| 1 | Medium | ATOUT.sql inserted a row before the tables were journaled, which fails under commitment control | Corrected |
| 2 | Medium, before going live | Nothing starts the Java against the real database and queue yet; only the version with CSV files can be started | Open, to be built and reviewed |
| 3 | Low | The guard against a second run: a connection without transactions, an error while closing, and a table that something else holds | Corrected, with 10 more tests |
| 4 | Low | A second run waits for the lock (about 60 seconds on an IBM i) before it gives up | Left: harmless |
| 5 | Low | Control characters in a reason and negative numbers, only possible from outside the entry screen | Left: the RPG has the same problem or cannot be compared |
| 6 | Low | One query for each day; the speed with very many days is unknown | Left: measure on the IBM i |

## How it was checked
- 600 random tests of the reviewer with the RPG and Java: 30,127 lines, no unexpected difference.
- 20,000 random sequences of runs that broke off at any point: HR always had the right days at the end. With the resend step taken out, the same test found 676 faults.
- Two runs at once with 60,000 days: every message went out once.

## Not proven
- Nothing has run on an IBM i: the lock, the journal, the queue call, the speed, and the wrong date of the RPG.
- It is not known how the HR system reads the messages.

## Before this goes live
1. Ask HR whether they read the messages with a real XML reader, what they do with a message that arrives twice, and whether they need the reason.
2. Give ATSENT to Java with its rows, after a last RPG run that ended normally. Try it on copies first: without changes the first run must send nothing.
3. Hold the RPG job and do not run ATTSCHED again.
4. Decide who sees a failed run and the days that were not sent.
5. Decide who may read ATOUT and how long its messages, which contain reasons, are kept.
6. List old reasons with & or <: HR probably never got those days.
