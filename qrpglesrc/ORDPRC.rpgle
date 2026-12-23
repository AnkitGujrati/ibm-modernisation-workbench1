     H DATEDIT(*YMD)
      * ORDPRC - Price an open order, apply discount, check credit, release or hold
     FORDHDR    UF   E           K DISK
     FORDDTL    IF   E           K DISK
     FCUSTMAST  IF   E           K DISK
     FITEMMAST  IF   E           K DISK
     FORDRPT    O    E             PRINTER OFLIND(*IN90)
     D TotAmt          S             11P 2
     D DiscPct         S              5P 2
     D LineAmt         S             11P 2
     D CreditOk        S              1A
     D BigOrder        C                   CONST(10000)
     C     *ENTRY        PLIST
     C                   PARM                    PORDNO            7 0
     C                   PARM                    PRTNCD            2
     C     DTLKEY        KLIST
     C                   KFLD                    OHORDN
     C* Find the order; it must exist and be open
     C                   MOVE      '00'          PRTNCD
     C     PORDNO        CHAIN     ORDHDR                             99
     C     *IN99         IFEQ      *ON
     C                   MOVE      '10'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     OHSTAT        IFNE      'O'
     C                   MOVE      '20'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     OHCUST        CHAIN     CUSTMAST                           98
     C  98               MOVE      '30'          PRTNCD
     C  98               GOTO      ENDPGM
     C                   EXSR      CALCTOT
     C                   EXSR      DISCNT
     C                   EXSR      CRDCHK
     C* Release the order when credit is fine, otherwise put it on hold
     C     CREDITOK      IFEQ      'Y'
     C                   Z-ADD     TOTAMT        OHTOTL
     C                   MOVE      'P'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   WRITE     RPTLINE
     C                   ELSE
     C                   MOVE      'H'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   MOVE      '40'          PRTNCD
     C                   ENDIF
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
     C* Add up all order lines at current item price
     C     CALCTOT       BEGSR
     C                   Z-ADD     0             TOTAMT
     C     DTLKEY        SETLL     ORDDTL
     C     DTLKEY        READE     ORDDTL                                 97
     C     *IN97         DOWEQ     *OFF
     C     ODITEM        CHAIN     ITEMMAST                           96
     C     *IN96         IFEQ      *OFF
     C     ODQTY         MULT(H)   IMPRICE       LINEAMT
     C                   ADD       LINEAMT       TOTAMT
     C                   ENDIF
     C     DTLKEY        READE     ORDDTL                                 97
     C                   ENDDO
     C                   ENDSR
     C* Volume discount, or wholesale discount
     C     DISCNT        BEGSR
     C                   Z-ADD     0             DISCPCT
     C                   SELECT
     C     TOTAMT        WHENGE    BIGORDER
     C                   Z-ADD     10            DISCPCT
     C     TOTAMT        WHENGE    5000
     C                   Z-ADD     5             DISCPCT
     C     CMTYPE        WHENEQ    'W'
     C                   Z-ADD     2             DISCPCT
     C                   ENDSL
     C                   EVAL(H)   TotAmt = TotAmt - (TotAmt * DiscPct / 100)
     C                   ENDSR
     C* Credit check: external checker, then exposure against the limit
     C     CRDCHK        BEGSR
     C                   MOVE      'Y'           CREDITOK
     C                   CALL      'CRDCHKR'                            95
     C                   PARM                    OHCUST
     C                   PARM                    TOTAMT
     C                   PARM                    CREDITOK
     C     CMBAL         ADD       TOTAMT        WRKEXP           11 2
     C     WRKEXP        IFGT      CMCRLM
     C                   MOVE      'N'           CREDITOK
     C                   ENDIF
     C                   ENDSR
