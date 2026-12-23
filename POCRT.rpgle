**FREE
// POCRT - Create a purchase order with one line, or add to an open one of today
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f VENDMAST keyed;
dcl-f ITEMMAST keyed;
dcl-f POHDRL1 usage(*update : *output) keyed;
dcl-f PODTL usage(*update : *output) keyed;
dcl-f INVBAL usage(*update) keyed;

dcl-pi *n;
  pVendor packed(5:0) const;
  pWhse char(3) const;
  pItem char(15) const;
  pQty packed(7:0) const;
  pPoNumber packed(7:0);
end-pi;

dcl-pr getNumber extpgm('GETNUM');
  type char(3) const;
  number packed(7:0);
end-pr;

dcl-s today packed(8:0);
dcl-s lineNo packed(3:0);
dcl-s lineCost packed(11:2);
dcl-c LEAD_DAYS 14;

pPoNumber = 0;
chain (pVendor) VENDMAST;
if not %found(VENDMAST) or VMSTAT <> 'A';
  return;
endif;
chain (pItem) ITEMMAST;
if not %found(ITEMMAST);
  return;
endif;

today = %dec(%date() : *iso);
eval(h) lineCost = pQty * IMCOST;

// POHDRL1 is keyed by vendor, warehouse and order date
chain (pVendor : pWhse : today) POHDRL1;
if %found(POHDRL1) and PHSTAT = 'O';
  PHTOTL += lineCost;
  pPoNumber = PHPONO;
  update POHDRR;
else;
  getNumber('PO ' : pPoNumber);
  clear POHDRR;
  PHPONO = pPoNumber;
  PHVEND = pVendor;
  PHWHSE = pWhse;
  PHDATE = today;
  PHDUE = %dec(%date() + %days(LEAD_DAYS) : *iso);
  PHSTAT = 'O';
  PHTOTL = lineCost;
  write POHDRR;
endif;

// Next free line number
lineNo = 0;
setgt (pPoNumber) PODTL;
readpe (pPoNumber) PODTL;
if not %eof(PODTL);
  lineNo = PDLINE;
endif;

clear PODTLR;
PDPONO = pPoNumber;
PDLINE = lineNo + 1;
PDITEM = pItem;
PDQTY = pQty;
PDCOST = IMCOST;
write PODTLR;

chain (pItem : pWhse) INVBAL;
if %found(INVBAL);
  IBONOR += pQty;
  update INVBALR;
endif;

return;
