**FREE
// CUSTSTM - Statement of open invoices for one customer
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f CUSTMAST keyed;
dcl-f ARINVL1 keyed;
dcl-f STMRPT printer oflind(overflow);

dcl-pi *n;
  pCust packed(7:0) const;
end-pi;

dcl-s overflow ind inz(*off);
dcl-s total packed(11:2) inz(0);
dcl-s today packed(8:0);

chain (pCust) CUSTMAST;
if %found(CUSTMAST);
  today = %dec(%date() : *iso);
  write STMHDR;

  setll (pCust) ARINVL1;
  reade (pCust) ARINVL1;
  dow not %eof(ARINVL1);
    if AISTAT = 'O';
      RSOPEN = AIAMT - AIPAID;
      if AIDUE < today;
        RSNOTE = 'OVERDUE';
      else;
        RSNOTE = *blanks;
      endif;
      if overflow;
        write STMHDR;
        overflow = *off;
      endif;
      write STMLIN;
      total += RSOPEN;
    endif;
    reade (pCust) ARINVL1;
  enddo;

  RSTOTL = total;
  write STMTOT;
endif;

*inlr = *on;
return;
