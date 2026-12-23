      * ORDALC - Allocate stock for every line of a priced order
     FORDHDR    UF   E           K DISK
     FORDDTL    UF   E           K DISK
     D Lines           S              5P 0
     D Short           S              5P 0
     C     *ENTRY        PLIST
     C                   PARM                    PORDNO            7 0
     C                   PARM                    PRTNCD            2
     C                   MOVE      '00'          PRTNCD
     C                   Z-ADD     0             LINES
     C                   Z-ADD     0             SHORT
     C     PORDNO        CHAIN     ORDHDR                             90
     C   90              MOVE      '10'          PRTNCD
     C   90              GOTO      ENDPGM
     C     OHSTAT        IFNE      'P'
     C     OHSTAT        ANDNE     'B'
     C                   MOVE      '20'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
      * On a backorder (B) retry, lines already allocated are skipped
     C     PORDNO        SETLL     ORDDTL
     C     PORDNO        READE     ORDDTL                                 91
     C     *IN91         DOWEQ     *OFF
     C                   ADD       1             LINES
     C     ODALOC        IFNE      'Y'
     C                   CALL      'INVALOC'
     C                   PARM      ODITEM        WITEM            15
     C                   PARM      OHWHSE        WWHSE             3
     C                   PARM      ODQTY         WQTY              7 0
     C                   PARM                    WOK               1
     C     WOK           IFEQ      'Y'
     C                   MOVE      'Y'           ODALOC
     C                   UPDATE    ORDDTLR
     C                   ELSE
     C                   ADD       1             SHORT
     C                   ENDIF
     C                   ENDIF
     C     PORDNO        READE     ORDDTL                                 91
     C                   ENDDO
      * A = fully allocated, B = backorder (return code 30)
     C                   SELECT
     C     LINES         WHENEQ    0
     C                   MOVE      '40'          PRTNCD
     C     SHORT         WHENEQ    0
     C                   MOVE      'A'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   OTHER
     C                   MOVE      'B'           OHSTAT
     C                   MOVE      '30'          PRTNCD
     C                   UPDATE    ORDHDRR
     C                   ENDSL
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
