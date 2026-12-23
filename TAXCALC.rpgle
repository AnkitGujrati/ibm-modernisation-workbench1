      * TAXCALC - Sales tax for a region; falls back to the default region
     FTAXTBL    IF   E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PREGN             3
     C                   PARM                    PAMT             11 2
     C                   PARM                    PTAX             11 2
     C                   Z-ADD     0             PTAX
     C     PREGN         CHAIN     TAXTBL                             90
     C     *IN90         IFEQ      *ON
     C                   MOVEL(P)  '*DF'         DFTRGN            3
     C     DFTRGN        CHAIN     TAXTBL                             90
     C                   ENDIF
     C     *IN90         IFEQ      *OFF
     C     TXEXMP        ANDNE     'Y'
     C                   EVAL(H)   PTAX = PAMT * TXRATE / 100
      * Some regions cap the tax on one invoice
     C     TXCAP         IFGT      0
     C     PTAX          ANDGT     TXCAP
     C                   Z-ADD     TXCAP         PTAX
     C                   ENDIF
     C                   ENDIF
     C                   RETURN
