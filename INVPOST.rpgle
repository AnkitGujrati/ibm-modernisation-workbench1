      * INVPOST - Post a stock movement and write the transaction record
      * Types: R receipt, S shipment, A adjustment, T transfer
     H DATEDIT(*YMD)
     FINVBAL    UF A E           K DISK
     FINVTRAN   O    E             DISK
     C     *ENTRY        PLIST
     C                   PARM                    PITEM            15
     C                   PARM                    PWHSE             3
     C                   PARM                    PTYPE             1
     C                   PARM                    PQTY              7 0
     C                   PARM                    PREF              7 0
     C                   PARM                    PRTN              2
     C     BALKEY        KLIST
     C                   KFLD                    PITEM
     C                   KFLD                    PWHSE
     C                   MOVE      '00'          PRTN
     C     BALKEY        CHAIN     INVBAL                             90
     C     *IN90         IFEQ      *ON
      * Only a receipt or transfer may open a new balance record
     C     PTYPE         IFEQ      'S'
     C     PTYPE         OREQ      'A'
     C                   MOVE      '10'          PRTN
     C                   GOTO      ENDPGM
     C                   ENDIF
     C                   CLEAR                   INVBALR
     C                   MOVEL     PITEM         IBITEM
     C                   MOVE      PWHSE         IBWHSE
     C                   ENDIF
     C                   SELECT
     C     PTYPE         WHENEQ    'S'
     C                   SUB       PQTY          IBOHND
     C                   SUB       PQTY          IBALOC
     C     PTYPE         WHENEQ    'R'
     C                   ADD       PQTY          IBOHND
     C                   SUB       PQTY          IBONOR
     C                   OTHER
     C                   ADD       PQTY          IBOHND
     C                   ENDSL
      * Never let the balance go negative
     C     IBOHND        IFLT      0
     C                   MOVE      '20'          PRTN
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     *IN90         IFEQ      *ON
     C                   WRITE     INVBALR
     C                   ELSE
     C                   UPDATE    INVBALR
     C                   ENDIF
     C                   EXSR      WRTTRN
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
     C     WRTTRN        BEGSR
     C                   MOVEL     PITEM         ITITEM
     C                   MOVE      PWHSE         ITWHSE
     C                   MOVE      PTYPE         ITTYPE
     C                   Z-ADD     PQTY          ITQTY
     C                   Z-ADD     PREF          ITREF
     C                   Z-ADD     *DATE         ITDATE
     C                   WRITE     INVTRANR
     C                   ENDSR
