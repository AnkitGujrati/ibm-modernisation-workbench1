      * PAYREG - Payroll register for a week and its ledger posting
     FPAYHIST   IF   E             DISK
     FEMPMAST   IF   E           K DISK
     FPAYRPT    O    E             PRINTER OFLIND(*IN80)
     D TotGrs          S             11P 2
     D TotTax          S             11P 2
     D TotNet          S             11P 2
     C     *ENTRY        PLIST
     C                   PARM                    PWEEK             6 0
     C                   WRITE     REGHDR
     C                   READ      PAYHIST                                90
     C     *IN90         DOWEQ     *OFF
     C     PYWEEK        IFEQ      PWEEK
     C     PYEMPN        CHAIN     EMPMAST                            91
     C   91              MOVE      *BLANKS       EMNAME
     C     *IN80         IFEQ      *ON
     C                   WRITE     REGHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     REGLIN
     C                   ADD       PYGROS        TOTGRS
     C                   ADD       PYTAX         TOTTAX
     C                   ADD       PYNET         TOTNET
     C                   ENDIF
     C                   READ      PAYHIST                                90
     C                   ENDDO
     C                   Z-ADD     TOTGRS        RPGROS
     C                   Z-ADD     TOTTAX        RPTAX
     C                   Z-ADD     TOTNET        RPNET
     C                   WRITE     REGTOT
      * Debit wages, credit tax payable and bank
     C                   Z-ADD     PWEEK         GREF              7 0
     C                   MOVE      'PAY'         GSRC              3
     C                   Z-ADD     600000        GACCT             6 0
     C                   Z-ADD     TOTGRS        GAMT             11 2
     C                   CALL      'GLPOST'      GLPRM
     C                   Z-ADD     230000        GACCT
     C                   Z-SUB     TOTTAX        GAMT
     C                   CALL      'GLPOST'      GLPRM
     C                   Z-ADD     100000        GACCT
     C                   Z-SUB     TOTNET        GAMT
     C                   CALL      'GLPOST'      GLPRM
     C                   SETON                                        LR
     C                   RETURN
     C     GLPRM         PLIST
     C                   PARM                    GACCT
     C                   PARM                    GAMT
     C                   PARM                    GSRC
     C                   PARM                    GREF
