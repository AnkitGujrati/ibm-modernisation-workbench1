**FREE
// ATTINQ - Who took how many leave and WFH days; option 5 shows the months
ctl-opt dftactgrp(*no) actgrp(*caller);

dcl-f ATTINQD workstn indds(dspInd) sfile(PEOSFL : rrn) sfile(MONSFL : monthRrn);
dcl-f ATEMP keyed;

dcl-pr countDays extpgm('ATTCNT');
  employee packed(7:0);
  fromMonth packed(6:0);
  toMonth packed(6:0);
  leaveDays packed(5:0);
  wfhDays packed(5:0);
end-pr;

dcl-ds dspInd len(99);
  exitKey ind pos(3);
  cancelKey ind pos(12);
  peopleDsp ind pos(31);
  peopleClr ind pos(32);
  monthsDsp ind pos(33);
  monthsClr ind pos(34);
end-ds;

dcl-c FIRST_MONTH 202604;
dcl-c LAST_MONTH 202612;
dcl-c PAGE_LIMIT 500;

dcl-s rrn packed(4:0);
dcl-s monthRrn packed(4:0);
dcl-s employee packed(7:0);
dcl-s fromMonth packed(6:0) inz(FIRST_MONTH);
dcl-s toMonth packed(6:0) inz(LAST_MONTH);
dcl-s month packed(6:0);
dcl-s leaveDays packed(5:0);
dcl-s wfhDays packed(5:0);

loadPeople();
dou exitKey;
  write PEOFTR;
  exfmt PEOCTL;
  if exitKey;
    leave;
  endif;

  QMSG = *blanks;
  if QFROM < FIRST_MONTH or QTO > LAST_MONTH or QFROM > QTO;
    QMSG = 'Months must be from 202604 to 202612';
  else;
    fromMonth = QFROM;
    toMonth = QTO;
    if peopleDsp;
      handleOptions();
    endif;
  endif;
  if not exitKey;
    loadPeople();
  endif;
enddo;

*inlr = *on;
return;

// Clear the list and count the days of every person again
dcl-proc loadPeople;
  peopleClr = *on;
  peopleDsp = *off;
  write PEOCTL;
  peopleClr = *off;
  rrn = 0;
  TLEAV = 0;
  TWFH = 0;
  QFROM = fromMonth;
  QTO = toMonth;

  setll *loval ATEMP;
  read ATEMP;
  dow not %eof(ATEMP) and rrn < PAGE_LIMIT;
    employee = AEEMPN;
    countDays(employee : fromMonth : toMonth : leaveDays : wfhDays);
    rrn += 1;
    POPT = ' ';
    PEMPN = AEEMPN;
    PNAME = AENAME;
    PDEPT = AEDEPT;
    PLEAV = leaveDays;
    PWFH = wfhDays;
    write PEOSFL;
    TLEAV += leaveDays;
    TWFH += wfhDays;
    read ATEMP;
  enddo;

  peopleDsp = (rrn > 0);
end-proc;

dcl-proc handleOptions;
  readc PEOSFL;
  dow not %eof(ATTINQD);
    if POPT = '5';
      showMonths();
      if exitKey;
        return;
      endif;
    endif;
    readc PEOSFL;
  enddo;
end-proc;

// The months of the person read from the list; all months are in one year
dcl-proc showMonths;
  monthsClr = *on;
  monthsDsp = *off;
  write MONCTL;
  monthsClr = *off;
  monthRrn = 0;

  employee = PEMPN;
  month = fromMonth;
  dow month <= toMonth;
    countDays(employee : month : month : leaveDays : wfhDays);
    monthRrn += 1;
    MMON = month;
    MLEAV = leaveDays;
    MWFH = wfhDays;
    write MONSFL;
    month += 1;
  enddo;

  monthsDsp = *on;
  write MONFTR;
  exfmt MONCTL;
end-proc;
