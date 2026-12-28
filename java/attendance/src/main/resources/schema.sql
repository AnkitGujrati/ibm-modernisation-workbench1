-- Attendance tables with the columns of the DDS in qddssrc.
-- For tests and new databases only: on IBM i the tables already exist.

CREATE TABLE ATEMP (
  AEEMPN DECIMAL(7, 0)  NOT NULL,
  AENAME CHAR(30)       NOT NULL,
  AEDEPT CHAR(3)        NOT NULL,
  PRIMARY KEY (AEEMPN)
);

CREATE TABLE ATDAY (
  ADEMPN DECIMAL(7, 0)  NOT NULL,
  ADDATE DECIMAL(8, 0)  NOT NULL,
  ADTYPE CHAR(1)        NOT NULL,
  ADREAS CHAR(30)       NOT NULL,
  PRIMARY KEY (ADEMPN, ADDATE)
);
