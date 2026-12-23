      * CUSTLST - Customer listing with region subtotals
     FCUSTML1   IF   E           K DISK
     FCUSRPT    O    E             PRINTER OFLIND(*IN80)
     D SavRgn          S              3A
     D RgnBal          S             13P 2
     D TotBal          S             13P 2
     D First           S              1A   INZ('Y')
     C                   SETON                                            80
     C     *LOVAL        SETLL     CUSTML1
     C                   READ      CUSTML1                                90
     C     *IN90         DOWEQ     *OFF
      * Control break on region
     C     CMREGN        IFNE      SAVRGN
     C     FIRST         IFEQ      'N'
     C                   EXSR      RGNTOT
     C                   ENDIF
     C                   MOVE      CMREGN        SAVRGN
     C                   MOVE      'N'           FIRST
     C                   ENDIF
     C     *IN80         IFEQ      *ON
     C                   WRITE     CUSHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     CUSLIN
     C                   ADD       CMBAL         RGNBAL
     C                   READ      CUSTML1                                90
     C                   ENDDO
     C     FIRST         IFEQ      'N'
     C                   EXSR      RGNTOT
     C                   ENDIF
     C                   Z-ADD     TOTBAL        RCTOT
     C                   WRITE     CUSTOT
     C                   SETON                                        LR
     C                   RETURN
     C     RGNTOT        BEGSR
     C                   MOVE      SAVRGN        RCREGN
     C                   Z-ADD     RGNBAL        RCRTOT
     C                   WRITE     CUSRGN
     C                   ADD       RGNBAL        TOTBAL
     C                   Z-ADD     0             RGNBAL
     C                   ENDSR
