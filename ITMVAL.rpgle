**FREE
// ITMVAL - Tell the caller whether an item can be sold
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ITEMMAST keyed;

dcl-pi *n;
  pItem char(15) const;
  pOk char(1);
end-pi;

pOk = 'N';
chain (pItem) ITEMMAST;
if %found(ITEMMAST) and IMSTAT = 'A' and IMPRICE > 0;
  pOk = 'Y';
endif;

return;
