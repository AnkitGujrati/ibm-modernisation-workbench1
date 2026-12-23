**FREE
// ORDPRG - Archive and delete finished orders older than a number of days
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f ORDHDR usage(*update : *delete) keyed;
dcl-f ORDDTL usage(*update : *delete) keyed;
dcl-f ORDHIST usage(*output);

dcl-pi *n;
  pDays packed(5:0) const;
end-pi;

dcl-s cutOff packed(8:0);
dcl-s lineCount packed(5:0);

// Refuse short periods: invoices are disputed for up to 90 days
if pDays < 90;
  *inlr = *on;
  return;
endif;
cutOff = %dec(%date() - %days(pDays) : *iso);

setll *loval ORDHDR;
read ORDHDR;
dow not %eof(ORDHDR);
  if OHDATE < cutOff and (OHSTAT = 'I' or OHSTAT = 'X');
    lineCount = 0;
    setll (OHORDN) ORDDTL;
    reade (OHORDN) ORDDTL;
    dow not %eof(ORDDTL);
      lineCount += 1;
      delete ORDDTLR;
      reade (OHORDN) ORDDTL;
    enddo;

    HHORDN = OHORDN;
    HHCUST = OHCUST;
    HHTOTL = OHTOTL;
    HHSTAT = OHSTAT;
    HHLINS = lineCount;
    write HISTREC;
    delete ORDHDRR;
  endif;
  read ORDHDR;
enddo;

*inlr = *on;
return;
