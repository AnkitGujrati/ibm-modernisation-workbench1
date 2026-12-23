**FREE
// CUSTAGE - Receivables aging: current, 30, 60, 90 and older per customer
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f AGERPT printer oflind(overflow);

dcl-ds inv qualified;
  cust packed(7:0);
  name char(30);
  due packed(8:0);
  open packed(11:2);
end-ds;

dcl-s overflow ind inz(*on);
dcl-s lastCust packed(7:0) inz(0);
dcl-s lastName char(30);
dcl-s bucket packed(11:2) dim(4);
dcl-s daysLate int(10);
dcl-s slot int(10);

exec sql declare ageCur cursor for
  select a.AICUST, c.CMNAME, a.AIDUE, a.AIAMT - a.AIPAID
    from ARINV a
    join CUSTMAST c on c.CMCUST = a.AICUST
   where a.AISTAT = 'O'
   order by a.AICUST, a.AIDUE;

exec sql open ageCur;
exec sql fetch next from ageCur into :inv;
dow sqlcode = 0;
  if inv.cust <> lastCust;
    printCustomer();
    lastCust = inv.cust;
    lastName = inv.name;
  endif;

  daysLate = %diff(%date() : %date(inv.due : *iso) : *days);
  select;
    when daysLate <= 0;
      slot = 1;
    when daysLate <= 30;
      slot = 2;
    when daysLate <= 60;
      slot = 3;
    other;
      slot = 4;
  endsl;
  bucket(slot) += inv.open;

  exec sql fetch next from ageCur into :inv;
enddo;
printCustomer();
exec sql close ageCur;

*inlr = *on;
return;

// Print the totals of the customer just finished
dcl-proc printCustomer;
  if lastCust = 0;
    return;
  endif;
  if overflow;
    write AGEHDR;
    overflow = *off;
  endif;
  RACUST = lastCust;
  RANAME = lastName;
  RACUR = bucket(1);
  RA30 = bucket(2);
  RA60 = bucket(3);
  RA90 = bucket(4);
  write AGELIN;
  clear bucket;
end-proc;
