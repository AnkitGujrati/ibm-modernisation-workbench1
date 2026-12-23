**FREE
// APMTCH - Three-way match: vendor invoice against order and receipt
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f APINV usage(*update) keyed;
dcl-f POHDR keyed;
dcl-f PODTL keyed;
dcl-f VENDMAST usage(*update) keyed;

dcl-pr postLedger extpgm('GLPOST');
  account packed(6:0) const;
  amount packed(11:2) const;
  source char(3) const;
  reference packed(7:0) const;
end-pr;

dcl-s received packed(11:2);
dcl-s difference packed(11:2);
dcl-c TOLERANCE 25.00;
dcl-c RECEIVED_NOT_INVOICED 210000;
dcl-c PAYABLES 200000;
dcl-c PRICE_VARIANCE 510000;

setll *loval APINV;
read APINV;
dow not %eof(APINV);
  if VISTAT = 'N';
    matchInvoice();
    update APINVR;
  endif;
  read APINV;
enddo;

*inlr = *on;
return;

dcl-proc matchInvoice;
  chain (VIPONO) POHDR;
  if not %found(POHDR) or PHVEND <> VIVEND;
    VISTAT = 'E';
    return;
  endif;

  received = 0;
  setll (VIPONO) PODTL;
  reade (VIPONO) PODTL;
  dow not %eof(PODTL);
    received += PDQRCV * PDCOST;
    reade (VIPONO) PODTL;
  enddo;

  difference = VIAMT - received;
  if %abs(difference) > TOLERANCE;
    VISTAT = 'D';
    return;
  endif;

  VISTAT = 'A';
  postLedger(RECEIVED_NOT_INVOICED : received : 'AP ' : VIPONO);
  postLedger(PRICE_VARIANCE : difference : 'AP ' : VIPONO);
  postLedger(PAYABLES : -VIAMT : 'AP ' : VIPONO);

  chain (VIVEND) VENDMAST;
  if %found(VENDMAST);
    VMBAL += VIAMT;
    update VENDREC;
  endif;
end-proc;
