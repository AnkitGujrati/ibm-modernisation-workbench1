-- The vendor table with the columns of the DDS in qddssrc.
-- For tests and new databases only: on IBM i the table already exists.

CREATE TABLE VENDMAST (
  VMVEND DECIMAL(5, 0)  NOT NULL,
  VMNAME CHAR(30)       NOT NULL,
  VMSTAT CHAR(1)        NOT NULL,
  VMBAL  DECIMAL(11, 2) NOT NULL,
  PRIMARY KEY (VMVEND)
);
