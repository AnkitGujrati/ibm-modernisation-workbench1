      * ORDINV - Create the invoice for a shipped order
     H DATEDIT(*YMD)
     FORDHDR    UF   E           K DISK
     FCUSTMAST  IF   E           K DISK
     FARINV     O    E             DISK
     C     *ENTRY        PLIST
     C                   PARM                    PORDNO            7 0
     C                   PARM                    PRTNCD            2
     C                   MOVE      '00'          PRTNCD
     C     PORDNO        CHAIN     ORDHDR                             90
     C     *IN90         IFEQ      *ON
     C     OHSTAT        ORNE      'S'
     C                   MOVE      '10'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     OHCUST        CHAIN     CUSTMAST                           91
     C   91              MOVE      '20'          PRTNCD
     C   91              GOTO      ENDPGM
     C                   CALL      'TAXCALC'
     C                   PARM      CMREGN        WREGN             3
     C                   PARM      OHTOTL        WAMT             11 2
     C                   PARM                    WTAX             11 2
     C                   CALL      'GETNUM'
     C                   PARM      'INV'         WTYPE             3
     C                   PARM                    WINVN             7 0
     C                   CALL      'DATEDUE'
     C                   PARM      *DATE         WDATE             8 0
     C                   PARM      CMTERM        WDAYS             3 0
     C                   PARM                    WDUE              8 0
     C                   CLEAR                   ARINVR
     C                   Z-ADD     WINVN         AIINVN
     C                   Z-ADD     OHCUST        AICUST
     C                   Z-ADD     OHORDN        AIORDN
     C                   Z-ADD     WDATE         AIDATE
     C                   Z-ADD     WDUE          AIDUE
     C     OHTOTL        ADD       WTAX          AIAMT
     C                   MOVE      'O'           AISTAT
     C                   WRITE     ARINVR
     C                   MOVE      'I'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   CALL      'CUSTBAL'
     C                   PARM      OHCUST        WCUST             7 0
     C                   PARM      AIAMT         WTOTL            11 2
     C                   EXSR      POSTGL
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
      * Debit receivables, credit sales and sales tax
     C     POSTGL        BEGSR
     C                   MOVE      'AR '         GSRC              3
     C                   Z-ADD     120000        GACCT             6 0
     C                   Z-ADD     AIAMT         GAMT             11 2
     C                   CALL      'GLPOST'      GLPRM
     C                   Z-ADD     400000        GACCT
     C                   Z-SUB     OHTOTL        GAMT
     C                   CALL      'GLPOST'      GLPRM
     C                   Z-ADD     220000        GACCT
     C                   Z-SUB     WTAX          GAMT
     C                   CALL      'GLPOST'      GLPRM
     C                   ENDSR
     C     GLPRM         PLIST
     C                   PARM                    GACCT
     C                   PARM                    GAMT
     C                   PARM                    GSRC
     C                   PARM                    WINVN
