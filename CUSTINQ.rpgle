**FREE
// CUSTINQ - Customer inquiry: details, credit position, links to orders and statement
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f CUSINQD workstn indds(dspInd);
dcl-f CUSTMAST keyed;

dcl-pr showOrders extpgm('ORDINQ');
  cust packed(7:0) const;
end-pr;
dcl-pr printStatement extpgm('CUSTSTM');
  cust packed(7:0) const;
end-pr;
dcl-pr checkCredit extpgm('CRDCHKR');
  cust packed(7:0);
  amount packed(11:2);
  ok char(1);
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
  ordersKey ind pos(6);
  stmtKey ind pos(7);
end-ds;

dcl-s custNo packed(7:0);
dcl-s testAmount packed(11:2) inz(1);
dcl-s ok char(1);

dou exitKey;
  exfmt CUSPMT;
  if exitKey;
    leave;
  endif;

  chain (QCUST) CUSTMAST;
  if not %found(CUSTMAST);
    QMSG = 'Customer not found';
    iter;
  endif;

  QMSG = *blanks;
  QAVAIL = CMCRLM - CMBAL;
  custNo = CMCUST;
  checkCredit(custNo : testAmount : ok);
  if ok = 'Y';
    QCRED = 'Credit OK';
  else;
    QCRED = 'Credit blocked';
  endif;

  exfmt CUSDTL;
  select;
    when ordersKey;
      showOrders(CMCUST);
    when stmtKey;
      printStatement(CMCUST);
      QMSG = 'Statement printed';
  endsl;
enddo;

*inlr = *on;
return;
