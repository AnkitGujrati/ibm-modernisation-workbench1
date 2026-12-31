-- The customer table with the columns of the DDS in qddssrc.
-- For tests and new databases only: on IBM i the table already exists.

CREATE TABLE CUSTMAST (
  CMCUST DECIMAL(7, 0)  NOT NULL,
  CMNAME CHAR(30)       NOT NULL,
  CMTYPE CHAR(1)        NOT NULL,
  CMSTAT CHAR(1)        NOT NULL,
  CMCRLM DECIMAL(11, 2) NOT NULL,
  CMBAL  DECIMAL(11, 2) NOT NULL,
  CMREGN CHAR(3)        NOT NULL,
  CMTERM DECIMAL(3, 0)  NOT NULL,
  CMSLSP DECIMAL(5, 0)  NOT NULL,
  CMCHGD DATE           NOT NULL,
  PRIMARY KEY (CMCUST)
);
