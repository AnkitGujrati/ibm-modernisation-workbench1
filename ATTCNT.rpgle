      * ATTCNT - Count the leave and WFH days of one person between two months
     FATDAY     IF   E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PEMP              7 0
     C                   PARM                    PFROM             6 0
     C                   PARM                    PTO               6 0
     C                   PARM                    PLEAV             5 0
     C                   PARM                    PWFH              5 0
     C     DAYKEY        KLIST
     C                   KFLD                    PEMP
     C                   KFLD                    FRMDAT
     C                   Z-ADD     0             PLEAV
     C                   Z-ADD     0             PWFH
      * First and last possible date of the months, as yyyymmdd
     C     PFROM         MULT      100           FRMDAT            8 0
     C     PTO           MULT      100           TODAT             8 0
     C                   ADD       99            TODAT
     C     DAYKEY        SETLL     ATDAY
     C     PEMP          READE     ATDAY                                  90
     C     *IN90         DOWEQ     *OFF
     C     ADDATE        IFGT      TODAT
     C                   LEAVE
     C                   ENDIF
     C     ADTYPE        IFEQ      'L'
     C                   ADD       1             PLEAV
     C                   ENDIF
     C     ADTYPE        IFEQ      'W'
     C                   ADD       1             PWFH
     C                   ENDIF
     C     PEMP          READE     ATDAY                                  90
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
