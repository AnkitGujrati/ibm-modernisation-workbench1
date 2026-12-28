**FREE
// ATTENT - Enter, change or delete leave and WFH days of a person
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ATTENTD workstn indds(dspInd);
dcl-f ATEMP keyed;
dcl-f ATDAY usage(*update : *output : *delete) keyed;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
end-ds;

dcl-c FIRST_DAY 20260401;
dcl-c LAST_DAY 20261231;
dcl-c A_MONDAY d'2024-01-01';

dcl-s day date;
dcl-s lastDay date;
dcl-s dayNumber packed(8:0);
dcl-s count packed(5:0);

dou exitKey;
  exfmt ENTRY;
  if exitKey;
    leave;
  endif;

  NMSG = *blanks;
  if entryIsValid();
    saveDays();
  endif;
enddo;

*inlr = *on;
return;

// Check the screen; the first mistake is shown in the message
dcl-proc entryIsValid;
  dcl-pi *n ind end-pi;

  NNAME = *blanks;
  chain (NEMPN) ATEMP;
  if not %found(ATEMP);
    NMSG = 'Employee not found';
    return *off;
  endif;
  NNAME = AENAME;

  test(de) *iso NFROM;
  if %error;
    NMSG = 'From date is not a valid date';
    return *off;
  endif;
  test(de) *iso NTO;
  if %error;
    NMSG = 'To date is not a valid date';
    return *off;
  endif;
  if NFROM < FIRST_DAY or NTO > LAST_DAY;
    NMSG = 'Dates must be from 20260401 to 20261231';
    return *off;
  endif;
  if NFROM > NTO;
    NMSG = 'From date is after to date';
    return *off;
  endif;
  if NTYPE <> 'L' and NTYPE <> 'W' and NTYPE <> 'D';
    NMSG = 'Type must be L, W or D';
    return *off;
  endif;
  return *on;
end-proc;

// One record for each working day; a day that exists already is changed
dcl-proc saveDays;
  count = 0;
  day = %date(NFROM : *iso);
  lastDay = %date(NTO : *iso);

  dow day <= lastDay;
    // Counted from a Monday, 5 and 6 are Saturday and Sunday
    if %rem(%diff(day : A_MONDAY : *days) : 7) < 5;
      dayNumber = %dec(day : *iso);
      chain (NEMPN : dayNumber) ATDAY;
      if %found(ATDAY);
        if NTYPE = 'D';
          delete ATDAYR;
        else;
          ADTYPE = NTYPE;
          ADREAS = NREAS;
          update ATDAYR;
        endif;
        count += 1;
      elseif NTYPE <> 'D';
        ADEMPN = NEMPN;
        ADDATE = dayNumber;
        ADTYPE = NTYPE;
        ADREAS = NREAS;
        write ATDAYR;
        count += 1;
      endif;
    endif;
    day += %days(1);
  enddo;

  if NTYPE = 'D';
    NMSG = %char(count) + ' days deleted';
  else;
    NMSG = %char(count) + ' days saved';
  endif;
end-proc;
