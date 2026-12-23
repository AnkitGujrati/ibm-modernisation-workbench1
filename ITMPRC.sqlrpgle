**FREE
// ITMPRC - Change the prices of an item class by a percentage
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-pi *n;
  pClass char(3) const;
  pPercent packed(5:2) const;
  pChanged packed(7:0);
end-pi;

dcl-pr logError extpgm('ERRLOGR');
  program char(10) const;
  code char(3) const;
  text char(50) const;
end-pr;

dcl-s belowCost int(10);

exec sql set option commit = *chg;
pChanged = 0;

// Changes of more than 25 percent are taken as typing errors
if %abs(pPercent) > 25 or pPercent = 0;
  logError('ITMPRC' : 'PCT' : 'Percentage refused: ' + %char(pPercent));
  *inlr = *on;
  return;
endif;

exec sql update ITEMMAST
            set IMPRICE = round(IMPRICE * (1 + :pPercent / 100), 2)
          where IMCLAS = :pClass and IMSTAT = 'A';
if sqlcode < 0;
  exec sql rollback;
  logError('ITMPRC' : 'SQL' : 'Update failed, SQLCODE ' + %char(sqlcode));
  *inlr = *on;
  return;
endif;

exec sql select count(*) into :belowCost
           from ITEMMAST
          where IMCLAS = :pClass and IMSTAT = 'A' and IMPRICE < IMCOST;

// All or nothing: one item below cost undoes the whole change
if belowCost > 0;
  exec sql rollback;
  logError('ITMPRC' : 'CST' : %char(belowCost) + ' items below cost');
else;
  exec sql commit;
  exec sql select count(*) into :pChanged
             from ITEMMAST
            where IMCLAS = :pClass and IMSTAT = 'A';
endif;

*inlr = *on;
return;
