      * ORDSHP - Confirm shipment: relieve stock and mark lines shipped
     FORDHDR    UF   E           K DISK
     FORDDTL    UF   E           K DISK
     FSHPRPT    O    E             PRINTER OFLIND(*IN80)
     C     *ENTRY        PLIST
     C                   PARM                    PORDNO            7 0
     C                   PARM                    PRTNCD            2
     C                   MOVE      '00'          PRTNCD
     C     PORDNO        CHAIN     ORDHDR                             90
     C     *IN90         IFEQ      *ON
     C     OHSTAT        ORNE      'A'
     C                   MOVE      '10'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
     C                   WRITE     SHPHDR
     C     PORDNO        SETLL     ORDDTL
     C     PORDNO        READE     ORDDTL                                 91
     C     *IN91         DOWEQ     *OFF
     C                   CALL      'INVPOST'
     C                   PARM      ODITEM        WITEM            15
     C                   PARM      OHWHSE        WWHSE             3
     C                   PARM      'S'           WTYPE             1
     C                   PARM      ODQTY         WQTY              7 0
     C                   PARM      PORDNO        WREF              7 0
     C                   PARM                    WRTN              2
     C     WRTN          IFEQ      '00'
     C                   Z-ADD     ODQTY         ODQSHP
     C                   UPDATE    ORDDTLR
     C                   WRITE     SHPLIN
     C                   ELSE
     C                   MOVE      '30'          PRTNCD
     C                   ENDIF
     C     *IN80         IFEQ      *ON
     C                   WRITE     SHPHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C     PORDNO        READE     ORDDTL                                 91
     C                   ENDDO
     C     PRTNCD        IFEQ      '00'
     C                   MOVE      'S'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   ENDIF
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
