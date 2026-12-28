**FREE
// ATTMNU - Menu of the leave and WFH application
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f ATTMNUD workstn indds(dspInd);

dcl-pr enterDays extpgm('ATTENT') end-pr;
dcl-pr whoTookDays extpgm('ATTINQ') end-pr;
dcl-pr printReport extpgm('ATTRPT');
  fromMonth packed(6:0);
  toMonth packed(6:0);
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
end-ds;

dcl-s fromMonth packed(6:0) inz(202604);
dcl-s toMonth packed(6:0) inz(202612);

dou exitKey;
  exfmt MENU;
  if exitKey;
    leave;
  endif;

  MMSG = *blanks;
  select;
    when MOPT = 1;
      enterDays();
    when MOPT = 2;
      whoTookDays();
    when MOPT = 3;
      printReport(fromMonth : toMonth);
      MMSG = 'Report printed';
    other;
      MMSG = 'Choose an option from the list';
  endsl;
enddo;

*inlr = *on;
return;
