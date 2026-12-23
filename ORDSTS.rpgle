      * ORDSTS - Count and value of orders by status
     FORDHDR    IF   E           K DISK
     FSTSRPT    O    E             PRINTER
     D Cnt             S              7P 0 DIM(7)
     D Amt             S             13P 2 DIM(7)
     D Sts             S              1A   DIM(7)
     D X               S              3P 0
     C                   EXSR      INIT
     C     *LOVAL        SETLL     ORDHDR
     C                   READ      ORDHDR                                 90
     C     *IN90         DOWEQ     *OFF
     C                   Z-ADD     1             X
     C     OHSTAT        LOOKUP    STS(X)                                 91
     C     *IN91         IFEQ      *ON
     C                   ADD       1             CNT(X)
     C                   ADD       OHTOTL        AMT(X)
     C                   ENDIF
     C                   READ      ORDHDR                                 90
     C                   ENDDO
     C                   WRITE     STSHDR
     C     1             DO        7             X
     C     CNT(X)        IFGT      0
     C                   MOVE      STS(X)        RSSTAT
     C                   Z-ADD     CNT(X)        RSCNT
     C                   Z-ADD     AMT(X)        RSAMT
     C                   WRITE     STSLIN
     C                   ENDIF
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
     C     INIT          BEGSR
     C                   MOVEA     'OHPABSI'     STS
     C                   Z-ADD     0             CNT
     C                   Z-ADD     0             AMT
     C                   ENDSR
