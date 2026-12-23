      * INVALOC - Allocate stock of one item in one warehouse
     FINVBAL    UF   E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PITEM            15
     C                   PARM                    PWHSE             3
     C                   PARM                    PQTY              7 0
     C                   PARM                    POK               1
     C     BALKEY        KLIST
     C                   KFLD                    PITEM
     C                   KFLD                    PWHSE
     C                   MOVE      'N'           POK
     C     BALKEY        CHAIN     INVBAL                             90
     C   90              GOTO      ENDPGM
      * Available = on hand less already allocated
     C     IBOHND        SUB       IBALOC        AVAIL             9 0
     C     AVAIL         IFGE      PQTY
     C                   ADD       PQTY          IBALOC
     C                   UPDATE    INVBALR
     C                   MOVE      'Y'           POK
     C                   ENDIF
     C     ENDPGM        TAG
     C                   SETON                                        LR
     C                   RETURN
