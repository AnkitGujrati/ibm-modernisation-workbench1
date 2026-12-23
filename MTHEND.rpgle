**FREE
// MTHEND - Month-end driver: runs the closing programs for the previous month
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-pr applyPayments extpgm('ARPAYP') end-pr;
dcl-pr matchInvoices extpgm('APMTCH') end-pr;
dcl-pr ageReceivables extpgm('CUSTAGE') end-pr;
dcl-pr valueStock extpgm('INVVAL') end-pr;
dcl-pr sumLedger extpgm('GLSUM');
  period packed(6:0);
end-pr;
dcl-pr trialBalance extpgm('GLTRIAL');
  period packed(6:0);
end-pr;
dcl-pr commissions extpgm('SLSCOM');
  period packed(6:0) const;
end-pr;
dcl-pr salesSummary extpgm('SLSSUM');
  period packed(6:0) const;
end-pr;
dcl-pr purgeOrders extpgm('ORDPRG');
  days packed(5:0) const;
end-pr;
dcl-pr logError extpgm('ERRLOGR');
  program char(10) const;
  code char(3) const;
  text char(50) const;
end-pr;

dcl-s period packed(6:0);
dcl-s lastMonth date(*iso);
dcl-c KEEP_DAYS 730;

lastMonth = %date() - %months(1);
period = %subdt(lastMonth : *years) * 100 + %subdt(lastMonth : *months);

monitor;
  applyPayments();
  matchInvoices();
  ageReceivables();
  valueStock();
  sumLedger(period);
  trialBalance(period);
  commissions(period);
  salesSummary(period);
  purgeOrders(KEEP_DAYS);
on-error;
  logError('MTHEND' : 'RUN' : 'Month end stopped, period ' + %char(period));
endmon;

*inlr = *on;
return;
