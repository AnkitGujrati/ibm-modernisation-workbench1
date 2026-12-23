**FREE
// ARPAYP - Apply customer payments to the oldest open invoices first
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f CASHRCPT usage(*update) keyed;
dcl-f ARINVL1 usage(*update) keyed;

dcl-pr adjustBalance extpgm('CUSTBAL');
  cust packed(7:0);
  amount packed(11:2);
end-pr;
dcl-pr postLedger extpgm('GLPOST');
  account packed(6:0) const;
  amount packed(11:2) const;
  source char(3) const;
  reference packed(7:0) const;
end-pr;

dcl-s remaining packed(11:2);
dcl-s openAmt packed(11:2);
dcl-s custNo packed(7:0);
dcl-s change packed(11:2);
dcl-c BANK 100000;
dcl-c RECEIVABLES 120000;

setll *loval CASHRCPT;
read CASHRCPT;
dow not %eof(CASHRCPT);
  if CRSTAT = 'N' and CRAMT > 0;
    applyPayment();

    custNo = CRCUST;
    change = -CRAMT;
    adjustBalance(custNo : change);
    postLedger(BANK : CRAMT : 'CSH' : CRRCPT);
    postLedger(RECEIVABLES : -CRAMT : 'CSH' : CRRCPT);

    // Whatever is left stays on account
    CRUNAP = remaining;
    CRSTAT = 'P';
    update CASHREC;
  endif;
  read CASHRCPT;
enddo;

*inlr = *on;
return;

dcl-proc applyPayment;
  remaining = CRAMT;
  setll (CRCUST) ARINVL1;
  reade (CRCUST) ARINVL1;
  dow not %eof(ARINVL1) and remaining > 0;
    if AISTAT = 'O';
      openAmt = AIAMT - AIPAID;
      if remaining >= openAmt;
        AIPAID = AIAMT;
        AISTAT = 'C';
        remaining -= openAmt;
      else;
        AIPAID += remaining;
        remaining = 0;
      endif;
      update ARINVR;
    endif;
    reade (CRCUST) ARINVL1;
  enddo;
end-proc;
