**FREE
// ORDRLS - Retry held orders: reopen each one and price it again
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f ORDHDR usage(*update) keyed;

dcl-pr priceOrder extpgm('ORDPRC');
  orderNo packed(7:0);
  returnCode char(2);
end-pr;
dcl-pr cancelOrder extpgm('ORDCNL');
  orderNo packed(7:0);
  returnCode char(2);
end-pr;

dcl-s orderNo packed(7:0);
dcl-s returnCode char(2);
dcl-s released int(10);
dcl-s stillHeld int(10);
dcl-s oldest packed(8:0);
dcl-c MAX_HOLD_DAYS 30;

oldest = %dec(%date() - %days(MAX_HOLD_DAYS) : *iso);

setll *loval ORDHDR;
read ORDHDR;
dow not %eof(ORDHDR);
  if OHSTAT = 'H';
    orderNo = OHORDN;
    if OHDATE < oldest;
      // Held too long: give up on it
      unlock ORDHDR;
      cancelOrder(orderNo : returnCode);
    else;
      OHSTAT = 'O';
      update ORDHDRR;
      priceOrder(orderNo : returnCode);
      if returnCode = '00';
        released += 1;
      else;
        stillHeld += 1;
      endif;
    endif;
  endif;
  read ORDHDR;
enddo;

dsply ('Released ' + %char(released) + ', held ' + %char(stillHeld));
*inlr = *on;
return;
