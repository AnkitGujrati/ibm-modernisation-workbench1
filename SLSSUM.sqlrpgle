**FREE
// SLSSUM - Rebuild the sales summary of a period by region and item class
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-pi *n;
  pPeriod packed(6:0) const;
end-pi;

dcl-pr logError extpgm('ERRLOGR');
  program char(10) const;
  code char(3) const;
  text char(50) const;
end-pr;

dcl-s fromDate packed(8:0);
dcl-s toDate packed(8:0);

exec sql set option commit = *none;

fromDate = pPeriod * 100 + 1;
toDate = pPeriod * 100 + 31;

exec sql delete from SLSSUMF where SSPERD = :pPeriod;

exec sql insert into SLSSUMF (SSPERD, SSREGN, SSCLAS, SSQTY, SSAMT)
  select :pPeriod, c.CMREGN, i.IMCLAS,
         sum(d.ODQSHP), sum(d.ODQSHP * d.ODPRIC)
    from ORDHDR h
    join ORDDTL d on d.ODORDN = h.OHORDN
    join CUSTMAST c on c.CMCUST = h.OHCUST
    join ITEMMAST i on i.IMITEM = d.ODITEM
   where h.OHSTAT = 'I'
     and h.OHDATE between :fromDate and :toDate
   group by c.CMREGN, i.IMCLAS;

select;
  when sqlcode = 100;
    logError('SLSSUM' : 'NON' : 'No sales in period ' + %char(pPeriod));
  when sqlcode < 0;
    logError('SLSSUM' : 'SQL' : 'Insert failed, SQLCODE ' + %char(sqlcode));
endsl;

*inlr = *on;
return;
