      * INVVAL - Stock valuation at cost, with total per item class
     FINVBAL    IF   E           K DISK
     FITEMMAST  IF   E           K DISK
     FVALRPT    O    E             PRINTER OFLIND(*IN80)
     D Cls             S              3A   DIM(50)
     D ClsVal          S             13P 2 DIM(50)
     D Used            S              3P 0
     D X               S              3P 0
     D Value           S             13P 2
     D Total           S             15P 2
     C                   WRITE     VALHDR
     C     *LOVAL        SETLL     INVBAL
     C                   READ      INVBAL                                 90
     C     *IN90         DOWEQ     *OFF
     C     IBITEM        CHAIN     ITEMMAST                           91
     C     *IN91         IFEQ      *OFF
     C     IBOHND        ANDGT     0
     C     IBOHND        MULT(H)   IMCOST        VALUE
     C                   ADD       VALUE         TOTAL
     C                   EXSR      ADDCLS
     C                   ENDIF
     C                   READ      INVBAL                                 90
     C                   ENDDO
     C     X             DOWLT     USED
     C                   ADD       1             X
     C                   MOVE      CLS(X)        RVCLAS
     C                   Z-ADD     CLSVAL(X)     RVAMT
     C     *IN80         IFEQ      *ON
     C                   WRITE     VALHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     VALLIN
     C                   ENDDO
     C                   Z-ADD     TOTAL         RVTOT
     C                   WRITE     VALTOT
     C                   SETON                                        LR
     C                   RETURN
      * Find the class in the table or add it
     C     ADDCLS        BEGSR
     C                   Z-ADD     1             X
     C     IMCLAS        LOOKUP    CLS(X)                                 92
     C     *IN92         IFEQ      *OFF
     C     USED          IFLT      50
     C                   ADD       1             USED
     C                   MOVE      IMCLAS        CLS(USED)
     C                   ENDIF
      * Table full: the last class also takes the rest
     C                   Z-ADD     USED          X
     C                   ENDIF
     C                   ADD       VALUE         CLSVAL(X)
     C                   Z-ADD     0             X
     C                   ENDSR
