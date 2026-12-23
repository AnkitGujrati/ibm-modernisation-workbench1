**FREE
// PRCCALC - Unit price for a customer: list price, type discount, quantity break
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f CUSTMAST keyed;
dcl-f ITEMMAST keyed;
dcl-f PRCTBL keyed;

dcl-pi *n;
  pCust packed(7:0) const;
  pItem char(15) const;
  pQty packed(7:0) const;
  pPrice packed(9:2);
end-pi;

dcl-s discount packed(5:2);
dcl-s floorPrice packed(9:2);

pPrice = 0;
discount = 0;

chain (pItem) ITEMMAST;
if not %found(ITEMMAST);
  return;
endif;
pPrice = IMPRICE;

chain (pCust) CUSTMAST;
if %found(CUSTMAST);
  chain (CMTYPE : IMCLAS) PRCTBL;
  if %found(PRCTBL);
    discount = PTPCT;
  endif;
endif;

discount += quantityBreak(pQty);
eval(h) pPrice = IMPRICE * (100 - discount) / 100;

// Never sell below cost plus five percent
eval(h) floorPrice = IMCOST * 1.05;
if pPrice < floorPrice;
  pPrice = floorPrice;
endif;

return;

dcl-proc quantityBreak;
  dcl-pi *n packed(5:2);
    qty packed(7:0) const;
  end-pi;

  select;
    when qty >= 1000;
      return 7.5;
    when qty >= 100;
      return 3;
    other;
      return 0;
  endsl;
end-proc;
