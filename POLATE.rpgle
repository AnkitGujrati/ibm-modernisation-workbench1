      * POLATE - Report open purchase orders past their due date
     H DATEDIT(*YMD)
     FPOHDR     IF   E           K DISK
     FVENDMAST  IF   E           K DISK
     FLATRPT    O    E             PRINTER OFLIND(*IN80)
     D Count           S              5P 0
     C                   Z-ADD     *DATE         TODAY             8 0
     C                   WRITE     LATHDR
     C     *LOVAL        SETLL     POHDR
     C                   READ      POHDR                                  90
     C     *IN90         DOWEQ     *OFF
     C     PHSTAT        IFEQ      'O'
     C     PHDUE         ANDLT     TODAY
     C     PHVEND        CHAIN     VENDMAST                           91
     C   91              MOVEL(P)  'UNKNOWN'     VMNAME
     C     *IN80         IFEQ      *ON
     C                   WRITE     LATHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     LATLIN
     C                   ADD       1             COUNT
     C                   ENDIF
     C                   READ      POHDR                                  90
     C                   ENDDO
     C     COUNT         IFEQ      0
     C                   WRITE     LATNON
     C                   ENDIF
     C                   SETON                                        LR
     C                   RETURN
