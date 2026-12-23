      * GLTRIAL - Trial balance for a period; warns when out of balance
     FGLBAL     IF   E           K DISK
     FGLACCT    IF   E           K DISK
     FTBRPT     O    E             PRINTER OFLIND(*IN80)
     D Debit           S             15P 2
     D Credit          S             15P 2
     C     *ENTRY        PLIST
     C                   PARM                    PPERD             6 0
     C                   WRITE     TBHDR
     C     *LOVAL        SETLL     GLBAL
     C                   READ      GLBAL                                  90
     C     *IN90         DOWEQ     *OFF
     C     GBPERD        IFEQ      PPERD
     C     GBAMT         ANDNE     0
     C     GBACCT        CHAIN     GLACCT                             91
     C   91              MOVEL(P)  'NOT ON FILE' GANAME
     C     GBAMT         IFGT      0
     C                   ADD       GBAMT         DEBIT
     C                   ELSE
     C                   SUB       GBAMT         CREDIT
     C                   ENDIF
     C     *IN80         IFEQ      *ON
     C                   WRITE     TBHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   WRITE     TBLIN
     C                   ENDIF
     C                   READ      GLBAL                                  90
     C                   ENDDO
     C                   Z-ADD     DEBIT         RBDEB
     C                   Z-ADD     CREDIT        RBCRD
     C                   WRITE     TBTOT
     C     DEBIT         IFNE      CREDIT
     C                   CALL      'ERRLOGR'
     C                   PARM      'GLTRIAL'     EPGM             10
     C                   PARM      'OOB'         ECODE             3
     C                   PARM      'OUT OF BAL'  ETEXT            50
     C                   ENDIF
     C                   SETON                                        LR
     C                   RETURN
