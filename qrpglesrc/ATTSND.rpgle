      * ATTSND - Send new, changed and deleted leave and WFH days to the HR system
      * One message for each day goes to data queue ATHRQ. ATSENT remembers what was sent.
     FATDAY     IF   E           K DISK
     FATSENT    UF A E           K DISK
     D MSG             S            500A
     D MSGLEN          S              5P 0
     D QNAME           S             10A   INZ('ATHRQ')
     D QLIB            S             10A   INZ('*LIBL')
     D VERB            S             10A
     D DAYTXT          S             10A
     D TYPTXT          S              5A
     D NUM8            S              8A
     C     *ENTRY        PLIST
     C                   PARM                    PCOUNT            5 0
     C     DAYKEY        KLIST
     C                   KFLD                    ADEMPN
     C                   KFLD                    ADDATE
     C     SNTKEY        KLIST
     C                   KFLD                    ASEMPN
     C                   KFLD                    ASDATE
     C                   Z-ADD     0             PCOUNT
     C                   Z-ADD     *DATE         TODAY             8 0
      * New and changed days
     C     *LOVAL        SETLL     ATDAY
     C                   READ      ATDAY                                  90
     C     *IN90         DOWEQ     *OFF
     C     DAYKEY        CHAIN     ATSENT                             91
     C     *IN91         IFEQ      *ON
     C                   Z-ADD     ADEMPN        ASEMPN
     C                   Z-ADD     ADDATE        ASDATE
     C                   Z-ADD     0             ASCNT
     C                   MOVEL     *BLANKS       ASSTAT
     C                   ENDIF
     C     ASSTAT        IFNE      'S'
     C     ADTYPE        ORNE      ASTYPE
     C     ADREAS        ORNE      ASREAS
     C     ASSTAT        IFEQ      'S'
     C                   EVAL      VERB = 'Change'
     C                   ELSE
     C                   EVAL      VERB = 'Process'
     C                   ENDIF
     C                   EVAL      ASTYPE = ADTYPE
     C                   EVAL      ASREAS = ADREAS
     C                   EVAL      ASSTAT = 'S'
     C                   EXSR      SNDMSG
     C     *IN91         IFEQ      *ON
     C                   WRITE     ATSENTR
     C                   ELSE
     C                   UPDATE    ATSENTR
     C                   ENDIF
     C                   ENDIF
     C                   READ      ATDAY                                  90
     C                   ENDDO
      * Days that were sent before and are deleted now
     C     *LOVAL        SETLL     ATSENT
     C                   READ      ATSENT                                 90
     C     *IN90         DOWEQ     *OFF
     C     ASSTAT        IFEQ      'S'
     C     SNTKEY        CHAIN     ATDAY                              92
     C     *IN92         IFEQ      *ON
     C                   EVAL      VERB = 'Cancel'
     C                   EVAL      ASSTAT = 'X'
     C                   EXSR      SNDMSG
     C                   UPDATE    ATSENTR
     C                   ENDIF
     C                   ENDIF
     C                   READ      ATSENT                                 90
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
      * Build the message and put it on the queue
     C     SNDMSG        BEGSR
     C                   ADD       1             ASCNT
     C                   ADD       1             PCOUNT
     C                   Z-ADD     TODAY         ASLAST
     C                   TIME                    NOW               6 0
     C     ASTYPE        IFEQ      'L'
     C                   EVAL      TYPTXT = 'LEAVE'
     C                   ELSE
     C                   EVAL      TYPTXT = 'WFH'
     C                   ENDIF
     C                   EVAL      MSG = '<' + %TRIM(VERB) + 'Attendance>' +
     C                             '<ApplicationArea><Sender>ATTAPP</Sender>'
     C                   EVAL      NUM8 = %EDITC(TODAY:'X')
     C                   EVAL      DAYTXT = %SUBST(NUM8:1:4) + '-' +
     C                             %SUBST(NUM8:5:2) + '-' + %SUBST(NUM8:7:2)
     C                   EVAL      MSG = %TRIM(MSG) + '<CreationDateTime>' +
     C                             DAYTXT + 'T' +
     C                             %SUBST(%EDITC(NOW:'X'):1:2) + ':' +
     C                             %SUBST(%EDITC(NOW:'X'):3:2) + ':' +
     C                             %SUBST(%EDITC(NOW:'X'):5:2) +
     C                             '</CreationDateTime>'
     C                   EVAL      MSG = %TRIM(MSG) + '<BODID>' +
     C                             %EDITC(ASEMPN:'X') + '-' + %EDITC(ASDATE:'X')
     C                             + '-' + %EDITC(ASCNT:'X') + '</BODID>' +
     C                             '</ApplicationArea><DataArea>'
     C                   EVAL      NUM8 = %EDITC(ASDATE:'X')
     C                   EVAL      DAYTXT = %SUBST(NUM8:1:4) + '-' +
     C                             %SUBST(NUM8:5:2) + '-' + %SUBST(NUM8:7:2)
     C                   EVAL      MSG = %TRIM(MSG) + '<' + %TRIM(VERB) + '/>' +
     C                             '<Attendance><EmployeeID>' +
     C                             %EDITC(ASEMPN:'X') + '</EmployeeID>'
     C                   EVAL      MSG = %TRIM(MSG) + '<Date>' + DAYTXT +
     C                             '</Date><Type>' + %TRIM(TYPTXT) + '</Type>'
     C                   EVAL      MSG = %TRIM(MSG) + '<Reason>' +
     C                             %TRIM(ASREAS) + '</Reason></Attendance>'
     C                   EVAL      MSG = %TRIM(MSG) + '</DataArea></' +
     C                             %TRIM(VERB) + 'Attendance>'
     C                   EVAL      MSGLEN = %LEN(%TRIMR(MSG))
     C                   CALL      'QSNDDTAQ'
     C                   PARM                    QNAME
     C                   PARM                    QLIB
     C                   PARM                    MSGLEN
     C                   PARM                    MSG
     C                   ENDSR
