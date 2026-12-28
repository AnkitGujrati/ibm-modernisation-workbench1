      * ATTRPT - Print the leave and WFH days of every person, with their months
     FATEMP     IF   E           K DISK
     FATTPRT    O    E             PRINTER OFLIND(*IN80)
     C     *ENTRY        PLIST
     C                   PARM                    PFROM             6 0
     C                   PARM                    PTO               6 0
     C                   Z-ADD     PFROM         RFROM
     C                   Z-ADD     PTO           RTO
     C                   Z-ADD     0             TPEOP
     C                   Z-ADD     0             TLEAV
     C                   Z-ADD     0             TWFH
     C                   WRITE     ATHDR
     C     *LOVAL        SETLL     ATEMP
     C                   READ      ATEMP                                  90
     C     *IN90         DOWEQ     *OFF
     C                   Z-ADD     AEEMPN        CEMP
     C                   Z-ADD     PFROM         CFROM
     C                   Z-ADD     PTO           CTO
     C                   CALL      'ATTCNT'      CNTPRM
     C                   Z-ADD     CLEAV         RLEAV
     C                   Z-ADD     CWFH          RWFH
     C                   ADD       1             TPEOP
     C                   ADD       CLEAV         TLEAV
     C                   ADD       CWFH          TWFH
     C                   EXSR      NEWPAG
     C                   WRITE     ATPER
      * One line for each month that has leave or WFH days
     C                   Z-ADD     PFROM         CURMON            6 0
     C     CURMON        DOWLE     PTO
     C                   Z-ADD     AEEMPN        CEMP
     C                   Z-ADD     CURMON        CFROM
     C                   Z-ADD     CURMON        CTO
     C                   CALL      'ATTCNT'      CNTPRM
     C     CLEAV         IFGT      0
     C     CWFH          ORGT      0
     C                   Z-ADD     CURMON        RMON
     C                   Z-ADD     CLEAV         RMLEAV
     C                   Z-ADD     CWFH          RMWFH
     C                   EXSR      NEWPAG
     C                   WRITE     ATMON
     C                   ENDIF
     C                   ADD       1             CURMON
     C                   ENDDO
     C                   READ      ATEMP                                  90
     C                   ENDDO
     C                   WRITE     ATTOT
     C                   SETON                                        LR
     C                   RETURN
      * Repeat the heading when the page is full
     C     NEWPAG        BEGSR
     C     *IN80         IFEQ      *ON
     C                   WRITE     ATHDR
     C                   MOVE      *OFF          *IN80
     C                   ENDIF
     C                   ENDSR
     C     CNTPRM        PLIST
     C                   PARM                    CEMP              7 0
     C                   PARM                    CFROM             6 0
     C                   PARM                    CTO               6 0
     C                   PARM                    CLEAV             5 0
     C                   PARM                    CWFH              5 0
