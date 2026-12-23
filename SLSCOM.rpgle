**FREE
// SLSCOM - Sales commission for a period on invoiced orders
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f SLSMAST usage(*update) keyed;
dcl-f ORDHDRL2 keyed;
dcl-f COMRPT printer;

dcl-pi *n;
  pPeriod packed(6:0) const;
end-pi;

dcl-s sales packed(11:2);
dcl-s commission packed(9:2);
dcl-c TARGET 50000;

write COMHDR;
setll *loval SLSMAST;
read SLSMAST;
dow not %eof(SLSMAST);
  sales = salesOf(SMSLSP);

  // Double rate on the part above the target
  eval(h) commission = sales * SMRATE / 100;
  if sales > TARGET;
    eval(h) commission += (sales - TARGET) * SMRATE / 100;
  endif;

  RMSALE = sales;
  RMCOMM = commission;
  write COMLIN;
  SMYTD += commission;
  update SLSREC;
  read SLSMAST;
enddo;

*inlr = *on;
return;

// ORDHDRL2 is keyed by salesperson
dcl-proc salesOf;
  dcl-pi *n packed(11:2);
    person packed(5:0) const;
  end-pi;
  dcl-s total packed(11:2) inz(0);

  setll (person) ORDHDRL2;
  reade (person) ORDHDRL2;
  dow not %eof(ORDHDRL2);
    if OHSTAT = 'I' and %int(OHDATE / 100) = pPeriod;
      total += OHTOTL;
    endif;
    reade (person) ORDHDRL2;
  enddo;
  return total;
end-proc;
