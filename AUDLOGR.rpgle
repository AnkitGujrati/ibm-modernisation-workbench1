**FREE
// AUDLOGR - Write one audit record for a changed master record
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f AUDITLOG usage(*output);

dcl-pi *n;
  pKey packed(7:0) const;
  pAction char(10) const;
end-pi;

dcl-ds pgmStat psds;
  jobUser char(10) pos(254);
end-ds;

clear AUDREC;
ALCUST = pKey;
ALACTN = pAction;
ALUSER = jobUser;
ALDATE = %date();
write AUDREC;
return;
