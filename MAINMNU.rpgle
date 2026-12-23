**FREE
// MAINMNU - Main menu of the order management application
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f MENUD workstn indds(dspInd);

dcl-pr custInquiry extpgm('CUSTINQ') end-pr;
dcl-pr custMaint extpgm('CUSTMNT') end-pr;
dcl-pr itemMaint extpgm('ITMMNT') end-pr;
dcl-pr empMaint extpgm('EMPMNT') end-pr;
dcl-pr custList extpgm('CUSTLST') end-pr;
dcl-pr lateOrders extpgm('POLATE') end-pr;
dcl-pr postCounts extpgm('INVCNT') end-pr;
dcl-pr vendorList extpgm('VNDLST');
  all char(1);
end-pr;
dcl-pr shipOrder extpgm('ORDSHP');
  orderNo packed(7:0);
  returnCode char(2);
end-pr;
dcl-pr payroll extpgm('PAYCALC');
  week packed(6:0);
end-pr;
dcl-pr payRegister extpgm('PAYREG');
  week packed(6:0);
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
end-ds;

dcl-s showAll char(1) inz('N');
dcl-s orderNo packed(7:0);
dcl-s returnCode char(2);
dcl-s week packed(6:0);

dou exitKey;
  exfmt MENU;
  if exitKey;
    leave;
  endif;

  MMSG = *blanks;
  select;
    when MOPT = 1;
      custInquiry();
    when MOPT = 2;
      custMaint();
    when MOPT = 3;
      itemMaint();
    when MOPT = 4;
      empMaint();
    when MOPT = 5;
      orderNo = MNUM;
      shipOrder(orderNo : returnCode);
      if returnCode <> '00';
        MMSG = 'Shipment failed, code ' + returnCode;
      endif;
    when MOPT = 6;
      custList();
    when MOPT = 7;
      vendorList(showAll);
    when MOPT = 8;
      lateOrders();
    when MOPT = 9;
      postCounts();
    when MOPT = 10;
      week = MNUM;
      payroll(week);
      payRegister(week);
    other;
      MMSG = 'Choose an option from the list';
  endsl;
enddo;

*inlr = *on;
return;
