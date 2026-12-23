**FREE
// INVREO - Reorder: create purchase orders for items below their reorder point
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f INVBAL keyed;
dcl-f ITEMMAST keyed;
dcl-f REORPT printer;

dcl-pr createPo extpgm('POCRT');
  vendor packed(5:0) const;
  whse char(3) const;
  item char(15) const;
  qty packed(7:0) const;
  poNumber packed(7:0);
end-pr;

dcl-s available packed(9:0);
dcl-s orderQty packed(7:0);
dcl-s poNumber packed(7:0);

write REOHDR;
setll *loval INVBAL;
read INVBAL;
dow not %eof(INVBAL);
  chain (IBITEM) ITEMMAST;
  if %found(ITEMMAST) and IMSTAT = 'A' and IMROQ > 0;
    available = IBOHND - IBALOC + IBONOR;
    if available < IMROP;
      // Round up to whole multiples of the reorder quantity
      orderQty = IMROQ;
      dow available + orderQty < IMROP;
        orderQty += IMROQ;
      enddo;
      createPo(IMVEND : IBWHSE : IBITEM : orderQty : poNumber);
      RRPONO = poNumber;
      RRQTY = orderQty;
      write REOLIN;
    endif;
  endif;
  read INVBAL;
enddo;

*inlr = *on;
return;
