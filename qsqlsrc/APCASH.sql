-- APCASH - Data area with the weekly cash limit, read by APPAYC.
-- Created with a CL command, run here through QCMDEXC.
CALL QSYS2.QCMDEXC('CRTDTAARA DTAARA(ORDDTA/APCASH) TYPE(*DEC) LEN(11 2) VALUE(50000)');
