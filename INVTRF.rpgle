**FREE
// INVTRF - Move stock between two warehouses
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f INVBAL keyed;
dcl-f WHSMAST keyed;

dcl-pi *n;
  pItem char(15);
  pFrom char(3);
  pTo char(3);
  pQty packed(7:0);
  pReturn char(2);
end-pi;

dcl-pr getNumber extpgm('GETNUM');
  type char(3) const;
  number packed(7:0);
end-pr;
dcl-pr postStock extpgm('INVPOST');
  item char(15);
  whse char(3);
  type char(1) const;
  qty packed(7:0);
  reference packed(7:0);
  returnCode char(2);
end-pr;

dcl-s reference packed(7:0);
dcl-s outQty packed(7:0);

pReturn = '00';

if pFrom = pTo or pQty <= 0;
  pReturn = '10';
  return;
endif;

chain (pTo) WHSMAST;
if not %found(WHSMAST) or WMSTAT <> 'A';
  pReturn = '20';
  return;
endif;

// Allocated stock must stay where it is
chain (pItem : pFrom) INVBAL;
if not %found(INVBAL) or IBOHND - IBALOC < pQty;
  pReturn = '30';
  return;
endif;

getNumber('TRF' : reference);
outQty = -pQty;
postStock(pItem : pFrom : 'T' : outQty : reference : pReturn);
if pReturn = '00';
  postStock(pItem : pTo : 'T' : pQty : reference : pReturn);
endif;

return;
