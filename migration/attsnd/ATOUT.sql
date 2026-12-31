-- ATOUT and ATRUN - Two new tables for the Java version of ATTSND, for Db2 for i (ATTSND-R21, ATTSND-R23)
-- Run once, before the first Java run, while nothing uses ATSENT.
--
-- NOT RUN. Nothing in this file has run on an IBM i. What it says about journals, commitment control, commands and
-- error numbers is general knowledge of Db2 for i and not something this repository shows. Try it in a test library.
--
-- HOW TO RUN: from top to bottom WITHOUT commitment control, so that each step is final before the next one:
--   - in Run SQL Scripts: set the isolation level of the connection to *NONE, or
--   - on a command line: RUNSQLSTM SRCSTMF('/your/path/ATOUT.sql') COMMIT(*NONE) NAMING(*SQL)
--     Its default is COMMIT(*CHG). Do not use that here.
-- A warning in step 1 that a table is not journaled (SQL7905) is expected; step 2 solves it. RUNSQLSTM may stop at it.
-- If a step fails, stop, correct it and go on from that step. The steps before it are done and fail a second time.
--
-- WHY THIS ORDER: Java saves the ATSENT row and the message in one transaction and holds the lock on ATRUN in another.
-- Under commitment control Db2 for i refuses a table that is not journaled (SQL7008). So: tables, journal, row.


-- STEP 1: THE TABLES

-- One row for each message to the HR system. A row with AOSENT = 0 still has to be sent.
-- The text contains the reason of the day. Nothing deletes old rows: how long they are kept is still to be decided.
-- Rows with AOSENT = 0 must never be deleted. The next run would not send them, and ATSENT says they are done.
CREATE TABLE ATTDTA.ATOUT (
  AOSEQ  DECIMAL(15, 0) NOT NULL,
  AOEMPN DECIMAL(7, 0)  NOT NULL,
  AODATE DECIMAL(8, 0)  NOT NULL,
  AOCNT  DECIMAL(5, 0)  NOT NULL,
  AOTEXT VARCHAR(500)   NOT NULL,
  AOSENT DECIMAL(14, 0) NOT NULL DEFAULT 0,
  PRIMARY KEY (AOSEQ)
) RCDFMT ATOUTR;

LABEL ON TABLE ATTDTA.ATOUT IS 'Messages to HR, noted before they are sent';
LABEL ON COLUMN ATTDTA.ATOUT (
  AOSEQ  TEXT IS 'Order of the messages',
  AOEMPN TEXT IS 'Employee number',
  AODATE TEXT IS 'Leave or WFH day yyyymmdd',
  AOCNT  TEXT IS 'Message number of the day',
  AOTEXT TEXT IS 'Message as sent',
  AOSENT TEXT IS 'Put on queue yyyymmddhhmmss, 0=not yet'
);

-- One row that a run keeps locked from start to end, so that a second run cannot start. It is never changed.
CREATE TABLE ATTDTA.ATRUN (
  ARPGM CHAR(10) NOT NULL,
  PRIMARY KEY (ARPGM)
) RCDFMT ATRUNR;

LABEL ON TABLE ATTDTA.ATRUN IS 'Locked while a program runs';
LABEL ON COLUMN ATTDTA.ATRUN (
  ARPGM TEXT IS 'Program that runs one at a time'
);


-- STEP 2: THE JOURNAL
-- A library made with CRTLIB, such as ATTDTA, normally journals no new table, and ATTBLD starts no journal for ATSENT.
-- Look first: DSPFD ATTDTA/ATSENT shows whether ATSENT is journaled, and in which journal.
--   - Not journaled: run all four commands. The names ATTRCV and ATTJRN are free to choose.
--   - Journaled already: leave out the first three, and put the name of that journal in the fourth.
-- A journal grows and needs its own clean-up. Like ATOUT, it contains the reasons.

CALL QSYS2.QCMDEXC('CRTJRNRCV JRNRCV(ATTDTA/ATTRCV)');
CALL QSYS2.QCMDEXC('CRTJRN JRN(ATTDTA/ATTJRN) JRNRCV(ATTDTA/ATTRCV)');
CALL QSYS2.QCMDEXC('STRJRNPF FILE(ATTDTA/ATSENT) JRN(ATTDTA/ATTJRN) IMAGES(*BOTH)');
CALL QSYS2.QCMDEXC('STRJRNPF FILE(ATTDTA/ATOUT ATTDTA/ATRUN) JRN(ATTDTA/ATTJRN) IMAGES(*BOTH)');


-- STEP 3: THE ROW THAT A RUN LOCKS

INSERT INTO ATTDTA.ATRUN (ARPGM) VALUES ('ATTSND');

-- CHECK: this must show one row with ATTSND.
-- If the row is missing, every Java run stops with "ATRUN has no row for ATTSND, see ATOUT.sql" and sends nothing.
-- Then run only the INSERT of step 3 again, and COMMIT if the connection uses commitment control.
-- (A comment, because RUNSQLSTM does not run a SELECT.)
--   SELECT ARPGM FROM ATTDTA.ATRUN
