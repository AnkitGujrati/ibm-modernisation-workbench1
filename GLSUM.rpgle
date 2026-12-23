      * GLSUM - Summarize ledger transactions of a period into balances
     FGLTRAN    IF   E             DISK
     FGLBAL     UF A E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PPERD             6 0
     C     BALKEY        KLIST
     C                   KFLD                    GTACCT
     C                   KFLD                    PPERD
      * Clear the period first so that the job can be rerun
     C                   EXSR      CLRPER
     C                   READ      GLTRAN                                 90
     C     *IN90         DOWEQ     *OFF
      * yyyymmdd / 100 gives yyyymm
     C     GTDATE        DIV       100           WPERD             6 0
     C     WPERD         IFEQ      PPERD
     C     BALKEY        CHAIN     GLBAL                              91
     C     *IN91         IFEQ      *ON
     C                   Z-ADD     GTACCT        GBACCT
     C                   Z-ADD     PPERD         GBPERD
     C                   Z-ADD     GTAMT         GBAMT
     C                   WRITE     GLBALR
     C                   ELSE
     C                   ADD       GTAMT         GBAMT
     C                   UPDATE    GLBALR
     C                   ENDIF
     C                   ENDIF
     C                   READ      GLTRAN                                 90
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
     C     CLRPER        BEGSR
     C     *LOVAL        SETLL     GLBAL
     C                   READ      GLBAL                                  92
     C     *IN92         DOWEQ     *OFF
     C     GBPERD        IFEQ      PPERD
     C                   Z-ADD     0             GBAMT
     C                   UPDATE    GLBALR
     C                   ENDIF
     C                   READ      GLBAL                                  92
     C                   ENDDO
     C                   ENDSR
