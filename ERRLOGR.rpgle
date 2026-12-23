**FREE
// ERRLOGR - Central error log: one record per problem, alert on severe codes
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ERRLOG usage(*output);

dcl-pi *n;
  pProgram char(10) const;
  pCode char(3) const;
  pText char(50) const;
end-pi;

dcl-pr runCommand extpgm('QCMDEXC');
  command char(200) const;
  length packed(15:5) const;
end-pr;

dcl-s cmd char(200);

ELPGM = pProgram;
ELCODE = pCode;
ELTEXT = pText;
ELDATE = %date();
ELTIME = %time();
write ERRREC;

// Out-of-balance and failed batch steps go to the operator as well
if pCode = 'OOB' or pCode = 'RUN';
  cmd = 'SNDMSG MSG(''' + %trim(pProgram) + ': ' + %trim(pText)
      + ''') TOUSR(*SYSOPR)';
  monitor;
    runCommand(cmd : %len(%trimr(cmd)));
  on-error;
    // The log record is already written, so carry on
  endmon;
endif;

return;
