**FREE
// PORCV - Receive goods against a purchase order line
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f POHDR usage(*update) keyed;
dcl-f PODTL usage(*update) keyed;

dcl-pi *n;
  pPoNumber packed(7:0);
  pLine packed(3:0);
  pQty packed(7:0);
  pReturn char(2);
end-pi;

dcl-pr postStock extpgm('INVPOST');
  item char(15);
  whse char(3);
  type char(1) const;
  qty packed(7:0);
  reference packed(7:0);
  returnCode char(2);
end-pr;
dcl-pr postLedger extpgm('GLPOST');
  account packed(6:0) const;
  amount packed(11:2) const;
  source char(3) const;
  reference packed(7:0) const;
end-pr;

dcl-s value packed(11:2);
dcl-s allReceived ind;
dcl-c INVENTORY 140000;
dcl-c RECEIVED_NOT_INVOICED 210000;

pReturn = '00';
chain(n) (pPoNumber) POHDR;
if not %found(POHDR) or PHSTAT <> 'O';
  pReturn = '10';
  return;
endif;

chain (pPoNumber : pLine) PODTL;
if not %found(PODTL);
  pReturn = '20';
  return;
endif;

// Up to 10 percent more than ordered is accepted
if PDQRCV + pQty > PDQTY * 1.10;
  unlock PODTL;
  pReturn = '30';
  return;
endif;

postStock(PDITEM : PHWHSE : 'R' : pQty : pPoNumber : pReturn);
if pReturn <> '00';
  unlock PODTL;
  return;
endif;

PDQRCV += pQty;
eval(h) value = pQty * PDCOST;
update PODTLR;
postLedger(INVENTORY : value : 'RCV' : pPoNumber);
postLedger(RECEIVED_NOT_INVOICED : -value : 'RCV' : pPoNumber);

// Close the order once every line is complete
allReceived = *on;
setll (pPoNumber) PODTL;
reade(n) (pPoNumber) PODTL;
dow not %eof(PODTL);
  if PDQRCV < PDQTY;
    allReceived = *off;
    leave;
  endif;
  reade(n) (pPoNumber) PODTL;
enddo;

if allReceived;
  chain (pPoNumber) POHDR;
  if %found(POHDR);
    PHSTAT = 'R';
    update POHDRR;
  endif;
endif;

return;
