**FREE
// CUSTMNT - Customer maintenance: look up a customer, change name, credit limit and status
ctl-opt dftactgrp(*no) actgrp(*caller) option(*srcstmt);

dcl-f CUSTDSP workstn indds(dspInd);
dcl-f CUSTMAST usage(*update) keyed;
dcl-f AUDITLOG usage(*output);

dcl-pr logChange extpgm('AUDLOGR');
  custNo packed(7:0) const;
  action char(10) const;
end-pr;

dcl-ds dspInd;
  exitKey ind pos(3);
  cancelKey ind pos(12);
  errFound ind pos(50);
end-ds;

dcl-s done ind inz(*off);
dcl-s oldLimit packed(11:2);
dcl-s openOrders int(10);
dcl-c MAX_LIMIT 500000;

dow not done;
  exfmt PROMPT;
  if exitKey;
    done = *on;
    iter;
  endif;

  chain (SCUSTNO) CUSTMAST;
  if not %found(CUSTMAST);
    errFound = *on;
    SMSG = 'Customer not found';
    iter;
  endif;

  loadScreen();
  exfmt DETAIL;
  if cancelKey;
    unlock CUSTMAST;
    iter;
  endif;

  if validate();
    saveCustomer();
  endif;
enddo;

*inlr = *on;
return;

// Copy the record to the screen and remember the old limit
dcl-proc loadScreen;
  SNAME = CMNAME;
  SLIMIT = CMCRLM;
  SSTAT = CMSTAT;
  oldLimit = CMCRLM;
  errFound = *off;
end-proc;

// All checks must pass before the record is saved
dcl-proc validate;
  dcl-pi *n ind end-pi;

  errFound = *off;
  if SNAME = *blanks;
    SMSG = 'Name is required';
    errFound = *on;
    return *off;
  endif;

  if SLIMIT > MAX_LIMIT;
    SMSG = 'Limit is above the maximum';
    errFound = *on;
    return *off;
  endif;

  if SLIMIT > oldLimit * 1.5 and CMSTAT <> 'A';
    SMSG = 'Increase over 50% needs an active customer';
    errFound = *on;
    return *off;
  endif;

  exec sql select count(*) into :openOrders
             from ORDHDR
            where OHCUST = :SCUSTNO and OHSTAT = 'O';

  if SSTAT = 'C' and openOrders > 0;
    SMSG = 'Cannot close a customer with open orders';
    errFound = *on;
    return *off;
  endif;

  return *on;
end-proc;

// Write the change and an audit record
dcl-proc saveCustomer;
  CMNAME = SNAME;
  CMCRLM = SLIMIT;
  CMSTAT = SSTAT;
  CMCHGD = %date();
  update CUSTREC;

  if SLIMIT <> oldLimit;
    logChange(SCUSTNO : 'LIMIT');
  endif;

  ALCUST = SCUSTNO;
  ALOLD = oldLimit;
  ALNEW = SLIMIT;
  ALDATE = %date();
  write AUDREC;
end-proc;
