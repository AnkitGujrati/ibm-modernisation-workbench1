**FREE
// ORDIMP - Turn staged web orders into orders; reject lines that fail checks
ctl-opt dftactgrp(*no) actgrp(*new);

dcl-f ORDSTG usage(*update) keyed;
dcl-f CUSTMAST keyed;
dcl-f ORDHDR usage(*output) keyed;
dcl-f ORDDTL usage(*output) keyed;

dcl-pr getNumber extpgm('GETNUM');
  type char(3) const;
  number packed(7:0);
end-pr;
dcl-pr itemValid extpgm('ITMVAL');
  item char(15) const;
  ok char(1);
end-pr;
dcl-pr getPrice extpgm('PRCCALC');
  cust packed(7:0) const;
  item char(15) const;
  qty packed(7:0) const;
  price packed(9:2);
end-pr;
dcl-pr logError extpgm('ERRLOGR');
  program char(10) const;
  code char(3) const;
  text char(50) const;
end-pr;

dcl-s lastRef char(12) inz(*blanks);
dcl-s orderNo packed(7:0);
dcl-s lineNo packed(3:0);
dcl-s ok char(1);
dcl-s price packed(9:2);

// The staging file is keyed by web reference and line
setll *loval ORDSTG;
read ORDSTG;
dow not %eof(ORDSTG);
  if SGSTAT = 'N';
    if lineIsValid();
      if SGREF <> lastRef;
        startOrder();
      endif;
      addLine();
      SGSTAT = 'P';
    else;
      SGSTAT = 'E';
      logError('ORDIMP' : 'REJ' : 'Rejected web order ' + SGREF);
    endif;
    update STGREC;
  endif;
  read ORDSTG;
enddo;

*inlr = *on;
return;

dcl-proc lineIsValid;
  dcl-pi *n ind end-pi;

  chain (SGCUST) CUSTMAST;
  if not %found(CUSTMAST) or CMSTAT <> 'A';
    return *off;
  endif;
  if SGQTY <= 0;
    return *off;
  endif;
  itemValid(SGITEM : ok);
  return (ok = 'Y');
end-proc;

dcl-proc startOrder;
  getNumber('ORD' : orderNo);
  lineNo = 0;
  lastRef = SGREF;
  clear ORDHDRR;
  OHORDN = orderNo;
  OHCUST = SGCUST;
  OHDATE = %dec(%date() : *iso);
  OHWHSE = SGWHSE;
  OHSLSP = CMSLSP;
  OHSTAT = 'O';
  write ORDHDRR;
end-proc;

dcl-proc addLine;
  lineNo += 1;
  getPrice(SGCUST : SGITEM : SGQTY : price);
  clear ORDDTLR;
  ODORDN = orderNo;
  ODLINE = lineNo;
  ODITEM = SGITEM;
  ODQTY = SGQTY;
  ODPRIC = price;
  ODALOC = 'N';
  write ORDDTLR;
end-proc;
