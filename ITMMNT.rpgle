**FREE
// ITMMNT - Item maintenance: add, change or deactivate an item
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ITMMNTD workstn indds(dspInd);
dcl-f ITEMMAST usage(*update : *output) keyed;
dcl-f VENDMAST keyed;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
  cancelKey ind pos(12);
  addMode ind pos(40);
end-ds;

dou exitKey;
  exfmt ITMPMT;
  if exitKey;
    leave;
  endif;

  chain (SITEM) ITEMMAST;
  addMode = not %found(ITEMMAST);
  if addMode;
    clear ITEMREC;
    IMITEM = SITEM;
    IMSTAT = 'A';
  endif;
  toScreen();

  dou SMSG = *blanks;
    exfmt ITMDTL;
    if exitKey or cancelKey;
      leave;
    endif;
    checkInput();
  enddo;

  if exitKey or cancelKey;
    if not addMode;
      unlock ITEMMAST;
    endif;
    iter;
  endif;
  saveItem();
enddo;

*inlr = *on;
return;

dcl-proc toScreen;
  SDESC = IMDESC;
  SPRICE = IMPRICE;
  SCOST = IMCOST;
  SCLAS = IMCLAS;
  SVEND = IMVEND;
  SISTS = IMSTAT;
  SMSG = *blanks;
end-proc;

dcl-proc checkInput;
  SMSG = *blanks;
  if SDESC = *blanks;
    SMSG = 'Description is required';
    return;
  endif;
  if SPRICE < SCOST;
    SMSG = 'Price is below cost';
    return;
  endif;
  setll (SVEND) VENDMAST;
  if not %equal(VENDMAST);
    SMSG = 'Vendor does not exist';
    return;
  endif;
  if SISTS <> 'A' and SISTS <> 'I';
    SMSG = 'Status must be A or I';
  endif;
end-proc;

dcl-proc saveItem;
  IMDESC = SDESC;
  IMPRICE = SPRICE;
  IMCOST = SCOST;
  IMCLAS = SCLAS;
  IMVEND = SVEND;
  IMSTAT = SISTS;
  if addMode;
    write ITEMREC;
  else;
    update ITEMREC;
  endif;
end-proc;
