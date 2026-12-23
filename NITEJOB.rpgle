      * NITEJOB - Nightly batch driver
     H DATEDIT(*YMD)
     FORDHDR    IF   E           K DISK
     C                   CALL      'ORDIMP'                             95
     C                   EXSR      CHKERR
     C                   CALL      'ORDRLS'                             95
     C                   EXSR      CHKERR
      * Move every order one step further through its life cycle
     C     *LOVAL        SETLL     ORDHDR
     C                   READ      ORDHDR                                 90
     C     *IN90         DOWEQ     *OFF
     C                   Z-ADD     OHORDN        WORDN             7 0
     C                   MOVE      *BLANKS       WRTN              2
     C                   SELECT
     C     OHSTAT        WHENEQ    'O'
     C                   MOVEL(P)  'ORDPRC'      WPGM             10
     C     OHSTAT        WHENEQ    'P'
     C     OHSTAT        OREQ      'B'
     C                   MOVEL(P)  'ORDALC'      WPGM
     C     OHSTAT        WHENEQ    'S'
     C                   MOVEL(P)  'ORDINV'      WPGM
     C                   OTHER
     C                   MOVE      *BLANKS       WPGM
     C                   ENDSL
     C     WPGM          IFNE      *BLANKS
     C                   CALL      WPGM                                 95
     C                   PARM                    WORDN
     C                   PARM                    WRTN
     C                   EXSR      CHKERR
     C                   ENDIF
     C                   READ      ORDHDR                                 90
     C                   ENDDO
     C                   CALL      'INVREO'                             95
     C                   EXSR      CHKERR
     C                   CALL      'ARDUNN'                             95
     C                   EXSR      CHKERR
     C                   CALL      'ORDSTS'                             95
     C                   EXSR      CHKERR
     C                   SETON                                        LR
     C                   RETURN
      * A failed step is logged and the run goes on
     C     CHKERR        BEGSR
     C     *IN95         IFEQ      *ON
     C                   CALL      'ERRLOGR'
     C                   PARM      'NITEJOB'     EPGM             10
     C                   PARM      'RUN'         ECODE             3
     C                   PARM      'STEP FAILED' ETEXT            50
     C                   SETOFF                                         95
     C                   ENDIF
     C                   ENDSR
