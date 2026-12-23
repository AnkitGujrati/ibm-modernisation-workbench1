**FREE
// APPAY - Pay approved vendor invoices that are due, within a cash limit
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f APINV usage(*update) keyed;
dcl-f VENDMAST usage(*update) keyed;
dcl-f CHKRPT printer;

dcl-pi *n;
  pCashLimit packed(11:2) const;
end-pi;

dcl-pr getNumber extpgm('GETNUM');
  type char(3) const;
  number packed(7:0);
end-pr;
dcl-pr postLedger extpgm('GLPOST');
  account packed(6:0) const;
  amount packed(11:2) const;
  source char(3) const;
  reference packed(7:0) const;
end-pr;

dcl-s cashLeft packed(11:2);
dcl-s payUntil packed(8:0);
dcl-s checkNo packed(7:0);
dcl-c PAYABLES 200000;
dcl-c BANK 100000;

cashLeft = pCashLimit;
payUntil = %dec(%date() + %days(7) : *iso);

setll *loval APINV;
read APINV;
dow not %eof(APINV);
  if VISTAT = 'A' and VIDUE <= payUntil and VIAMT <= cashLeft;
    chain (VIVEND) VENDMAST;
    // Vendors on hold are skipped, not rejected
    if %found(VENDMAST) and VMSTAT = 'A';
      getNumber('CHK' : checkNo);
      RKCHEK = checkNo;
      write CHKLIN;
      VMBAL -= VIAMT;
      update VENDREC;
      VISTAT = 'P';
      VIPAID = VIAMT;
      cashLeft -= VIAMT;
      postLedger(PAYABLES : VIAMT : 'CHK' : checkNo);
      postLedger(BANK : -VIAMT : 'CHK' : checkNo);
      update APINVR;
    endif;
  endif;
  read APINV;
enddo;

*inlr = *on;
return;
