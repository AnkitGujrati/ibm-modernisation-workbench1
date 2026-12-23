      * ORDCNL - Cancel an order and give back its allocated stock
     FORDHDR    UF   E           K DISK
     FORDDTL    IF   E           K DISK
     FINVBAL    UF   E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PORDNO            7 0
     C                   PARM                    PRTNCD            2
     C     BALKEY        KLIST
     C                   KFLD                    ODITEM
     C                   KFLD                    OHWHSE
     C                   MOVE      '00'          PRTNCD
     C     PORDNO        CHAIN     ORDHDR                             90
     C   90              MOVE      '10'          PRTNCD
     C   90              GOTO      ENDPGM
      * Shipped, invoiced and cancelled orders cannot be cancelled
     C     OHSTAT        IFEQ      'S'
     C     OHSTAT        OREQ      'I'
     C     OHSTAT        OREQ      'X'
     C                   MOVE      '20'          PRTNCD
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     OHSTAT        IFEQ      'A'
     C     OHSTAT        OREQ      'B'
     C                   EXSR      FREEST
     C                   ENDIF
     C                   MOVE      'X'           OHSTAT
     C                   UPDATE    ORDHDRR
     C                   CALL      'AUDLOGR'
     C                   PARM      OHCUST        AKEY              7 0
     C                   PARM      'ORDCANCEL'   AACTN            10
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
      * Release the allocation line by line
     C     FREEST        BEGSR
     C     PORDNO        SETLL     ORDDTL
     C     PORDNO        READE     ORDDTL                                 91
     C     *IN91         DOWEQ     *OFF
     C     ODALOC        IFEQ      'Y'
     C     BALKEY        CHAIN     INVBAL                             92
     C     *IN92         IFEQ      *OFF
     C                   SUB       ODQTY         IBALOC
     C     IBALOC        IFLT      0
     C                   Z-ADD     0             IBALOC
     C                   ENDIF
     C                   UPDATE    INVBALR
     C                   ENDIF
     C                   ENDIF
     C     PORDNO        READE     ORDDTL                                 91
     C                   ENDDO
     C                   ENDSR
