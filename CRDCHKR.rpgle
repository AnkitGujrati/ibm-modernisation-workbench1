      * CRDCHKR - Credit check: active, within limit, nothing long overdue
     H DATEDIT(*YMD)
     FCUSTMAST  IF   E           K DISK
     FARINVL1   IF   E           K DISK
     D OverDue         S             11P 2
     D CutOff          S              8P 0
     C     *ENTRY        PLIST
     C                   PARM                    PCUST             7 0
     C                   PARM                    PAMT             11 2
     C                   PARM                    POK               1
     C                   MOVE      'N'           POK
     C     PCUST         CHAIN     CUSTMAST                           90
     C     *IN90         IFEQ      *ON
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     CMSTAT        IFNE      'A'
     C                   GOTO      ENDPGM
     C                   ENDIF
      * New exposure must stay inside the credit limit
     C     CMBAL         ADD       PAMT          EXPOSE           11 2
     C     EXPOSE        IFGT      CMCRLM
     C                   GOTO      ENDPGM
     C                   ENDIF
     C                   EXSR      CHKOVR
      * Up to 500.00 overdue is tolerated
     C     OVERDUE       IFLE      500
     C                   MOVE      'Y'           POK
     C                   ENDIF
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
      * Add up unpaid invoices past their due date
     C     CHKOVR        BEGSR
     C                   Z-ADD     0             OVERDUE
     C                   Z-ADD     *DATE         CUTOFF
     C     PCUST         SETLL     ARINVL1
     C     PCUST         READE     ARINVL1                                91
     C     *IN91         DOWEQ     *OFF
     C     AISTAT        IFEQ      'O'
     C     AIDUE         ANDLT     CUTOFF
     C                   EVAL      OverDue = OverDue + AIAMT - AIPAID
     C                   ENDIF
     C     PCUST         READE     ARINVL1                                91
     C                   ENDDO
     C                   ENDSR
