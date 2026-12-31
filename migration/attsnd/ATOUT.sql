-- ATOUT and ATRUN - Two new tables for the Java version of ATTSND, for Db2 for i (ATTSND-R21, ATTSND-R23)
-- Run once, before the first Java run. These statements have not been run on an IBM i.
--
-- JOURNALING. The ATSENT row and the message are saved in one transaction, and the run lock is held in another.
-- Db2 for i allows neither on a table without a journal (SQL7008). A library made with CRTLIB, such as ATTDTA,
-- normally starts no journal for a new table, and ATTBLD starts none for ATSENT. Check it first, for example with
-- DSPFD ATTDTA/ATSENT. If there is no journal yet, on a command line (the names ATTRCV and ATTJRN are free to choose):
--   CRTJRNRCV JRNRCV(ATTDTA/ATTRCV)
--   CRTJRN    JRN(ATTDTA/ATTJRN) JRNRCV(ATTDTA/ATTRCV)
--   STRJRNPF  FILE(ATTDTA/ATSENT ATTDTA/ATOUT ATTDTA/ATRUN) JRN(ATTDTA/ATTJRN) IMAGES(*BOTH)
-- A journal grows and needs its own clean-up. Like ATOUT, it contains the reasons.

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

INSERT INTO ATTDTA.ATRUN (ARPGM) VALUES ('ATTSND');
