**FREE
// DATEDUE - Add payment days to a date and move weekends to Monday
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-pi *n;
  pFrom packed(8:0);
  pDays packed(3:0);
  pDue packed(8:0);
end-pi;

dcl-s workDate date(*iso);
dcl-s dayNo int(10);
dcl-c KNOWN_MONDAY d'2024-01-01';

monitor;
  workDate = %date(pFrom : *iso) + %days(pDays);
on-error;
  pDue = 0;
  return;
endmon;

dayNo = %rem(%diff(workDate : KNOWN_MONDAY : *days) : 7);
if dayNo < 0;
  dayNo += 7;
endif;

// 0 = Monday, 5 = Saturday, 6 = Sunday
select;
  when dayNo = 5;
    workDate += %days(2);
  when dayNo = 6;
    workDate += %days(1);
endsl;

pDue = %dec(workDate : *iso);
return;
