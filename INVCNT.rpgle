      * INVCNT - Post cycle counts; large differences need a recount
     H DATEDIT(*YMD)
     FCNTFILE   UF   E           K DISK
     FINVBAL    UF   E           K DISK
     FCNTRPT    O    E             PRINTER
     D Diff            S              9P 0
     D Pct             S              7P 2
     C     BALKEY        KLIST
     C                   KFLD                    CTITEM
     C                   KFLD                    CTWHSE
     C                   WRITE     CNTHDR
     C     *LOVAL        SETLL     CNTFILE
     C                   READ      CNTFILE                                90
     C     *IN90         DOWEQ     *OFF
     C     CTSTAT        IFEQ      'N'
     C                   EXSR      ONECNT
     C                   ENDIF
     C                   READ      CNTFILE                                90
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
     C     ONECNT        BEGSR
     C     BALKEY        CHAIN     INVBAL                             91
     C     *IN91         IFEQ      *ON
     C                   MOVE      'E'           CTSTAT
     C                   UPDATE    CNTREC
     C                   LEAVESR
     C                   ENDIF
     C     CTQTY         SUB       IBOHND        DIFF
     C                   Z-ADD     0             PCT
     C     IBOHND        IFNE      0
     C                   EVAL(H)   Pct = %ABS(Diff) / IBOHND * 100
     C                   ENDIF
      * More than 10 percent out: hold for recount
     C     PCT           IFGT      10
     C                   MOVE      'R'           CTSTAT
     C                   UNLOCK    INVBAL
     C                   ELSE
     C                   Z-ADD     *DATE         IBLCNT
     C                   UPDATE    INVBALR
     C     DIFF          IFNE      0
     C                   CALL      'INVPOST'
     C                   PARM      CTITEM        WITEM            15
     C                   PARM      CTWHSE        WWHSE             3
     C                   PARM      'A'           WTYPE             1
     C                   PARM      DIFF          WQTY              7 0
     C                   PARM      0             WREF              7 0
     C                   PARM                    WRTN              2
     C                   ENDIF
     C                   MOVE      'P'           CTSTAT
     C                   ENDIF
     C                   UPDATE    CNTREC
     C                   Z-ADD     DIFF          RTDIFF
     C                   WRITE     CNTLIN
     C                   ENDSR
