**FREE
// ARDUNN - Reminder letters for overdue invoices; level 3 blocks the customer
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f ARINV usage(*update) keyed;
dcl-f CUSTMAST usage(*update) keyed;
dcl-f DUNRPT printer;

dcl-pr logChange extpgm('AUDLOGR');
  key packed(7:0) const;
  action char(10) const;
end-pr;

dcl-s daysLate int(10);
dcl-s level packed(1:0);

setll *loval ARINV;
read ARINV;
dow not %eof(ARINV);
  if AISTAT = 'O';
    daysLate = %diff(%date() : %date(AIDUE : *iso) : *days);
    level = reminderLevel(daysLate);

    // Send each level only once
    if level > AIDUNL;
      chain (AICUST) CUSTMAST;
      if %found(CUSTMAST);
        RDLEVL = level;
        RDDAYS = daysLate;
        write DUNLTR;
        if level = 3 and CMSTAT = 'A';
          CMSTAT = 'H';
          update CUSTREC;
          logChange(CMCUST : 'DUNNHOLD');
        else;
          unlock CUSTMAST;
        endif;
      endif;
      AIDUNL = level;
      update ARINVR;
    endif;
  endif;
  read ARINV;
enddo;

*inlr = *on;
return;

dcl-proc reminderLevel;
  dcl-pi *n packed(1:0);
    late int(10) const;
  end-pi;

  if late > 60;
    return 3;
  elseif late > 30;
    return 2;
  elseif late > 7;
    return 1;
  endif;
  return 0;
end-proc;
