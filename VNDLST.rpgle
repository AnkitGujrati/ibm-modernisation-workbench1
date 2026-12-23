      * VNDLST - Vendor listing, active vendors only unless asked for all
     FVENDMAST  IF   E           K DISK
     FVNDRPT    O    E             PRINTER OFLIND(*IN80)
     D Total           S             13P 2
     C     *ENTRY        PLIST
     C                   PARM                    PALL              1
     C                   WRITE     VNDHDR
     C     *LOVAL        SETLL     VENDMAST
     C                   READ      VENDMAST                               90
     C     *IN90         DOWEQ     *OFF
     C     VMSTAT        IFEQ      'A'
     C     PALL          OREQ      'Y'
     C     *IN80         IFEQ      *ON
     C                   WRITE     VNDHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     VNDLIN
     C                   ADD       VMBAL         TOTAL
     C                   ENDIF
     C                   READ      VENDMAST                               90
     C                   ENDDO
     C                   Z-ADD     TOTAL         RNTOT
     C                   WRITE     VNDTOT
     C                   SETON                                        LR
     C                   RETURN
