**FREE
// EMPMNT - Employee maintenance: change department, pay rate and status
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f EMPMNTD workstn indds(dspInd);
dcl-f EMPMAST usage(*update) keyed;

dcl-pr logChange extpgm('AUDLOGR');
  key packed(7:0) const;
  action char(10) const;
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
  cancelKey ind pos(12);
end-ds;

dcl-s oldRate packed(7:2);

dou exitKey;
  exfmt EMPPMT;
  if exitKey;
    leave;
  endif;

  chain (SEMPN) EMPMAST;
  if not %found(EMPMAST);
    SMSG = 'Employee not found';
    iter;
  endif;

  SDEPT = EMDEPT;
  SRATE = EMRATE;
  SESTS = EMSTAT;
  oldRate = EMRATE;
  SMSG = *blanks;
  exfmt EMPDTL;
  if exitKey or cancelKey;
    unlock EMPMAST;
    iter;
  endif;

  // Raises above 20 percent need personnel to enter them
  if SRATE > oldRate * 1.20;
    SMSG = 'Raise is above 20 percent';
    unlock EMPMAST;
    iter;
  endif;

  EMDEPT = SDEPT;
  EMRATE = SRATE;
  EMSTAT = SESTS;
  update EMPREC;
  if SRATE <> oldRate;
    logChange(EMEMPN : 'PAYRATE');
  endif;
  SMSG = 'Employee updated';
enddo;

*inlr = *on;
return;
