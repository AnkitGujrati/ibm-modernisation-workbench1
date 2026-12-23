**FREE
// ORDINQ - Order inquiry: orders of a customer in a subfile, option 4 cancels
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ORDINQD workstn indds(dspInd) sfile(ORDSFL : rrn);
dcl-f CUSTMAST keyed;
dcl-f ORDHDRL1 keyed;

dcl-pi *n;
  pCust packed(7:0) const;
end-pi;

dcl-pr cancelOrder extpgm('ORDCNL');
  orderNo packed(7:0);
  returnCode char(2);
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
  refreshKey ind pos(5);
  sflDsp ind pos(31);
  sflClr ind pos(32);
end-ds;

dcl-s rrn packed(4:0);
dcl-s orderNo packed(7:0);
dcl-s returnCode char(2);
dcl-c PAGE_LIMIT 500;

chain (pCust) CUSTMAST;
if not %found(CUSTMAST);
  *inlr = *on;
  return;
endif;

loadSubfile();
dou exitKey;
  write ORDFTR;
  exfmt ORDCTL;
  if exitKey;
    leave;
  endif;
  if not refreshKey and sflDsp;
    handleOptions();
  endif;
  loadSubfile();
enddo;

*inlr = *on;
return;

// Clear the list and fill it with the newest state of the orders
dcl-proc loadSubfile;
  sflClr = *on;
  sflDsp = *off;
  write ORDCTL;
  sflClr = *off;
  rrn = 0;

  setll (pCust) ORDHDRL1;
  reade (pCust) ORDHDRL1;
  dow not %eof(ORDHDRL1) and rrn < PAGE_LIMIT;
    rrn += 1;
    SOPT = ' ';
    SORDN = OHORDN;
    SDATE = OHDATE;
    SSTAT = OHSTAT;
    STOTL = OHTOTL;
    write ORDSFL;
    reade (pCust) ORDHDRL1;
  enddo;

  sflDsp = (rrn > 0);
end-proc;

dcl-proc handleOptions;
  readc ORDSFL;
  dow not %eof(ORDINQD);
    if SOPT = '4';
      orderNo = SORDN;
      cancelOrder(orderNo : returnCode);
      if returnCode = '00';
        SMSG = 'Order cancelled';
      else;
        SMSG = 'Order cannot be cancelled';
      endif;
    endif;
    readc ORDSFL;
  enddo;
end-proc;
