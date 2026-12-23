      * GLPOST - Write one general ledger transaction, debit positive
     H DATEDIT(*YMD)
     FGLACCT    IF   E           K DISK
     FGLTRAN    O    E             DISK
     C     *ENTRY        PLIST
     C                   PARM                    PACCT             6 0
     C                   PARM                    PAMT             11 2
     C                   PARM                    PSRC              3
     C                   PARM                    PREF              7 0
      * Nothing to post for a zero amount
     C     PAMT          IFEQ      0
     C                   GOTO      ENDPGM
     C                   ENDIF
     C     PACCT         CHAIN     GLACCT                             90
      * Unknown or closed accounts go to suspense
     C     *IN90         IFEQ      *ON
     C     GASTAT        ORNE      'A'
     C                   Z-ADD     999999        GTACCT
     C                   ELSE
     C                   Z-ADD     PACCT         GTACCT
     C                   ENDIF
     C                   Z-ADD     *DATE         GTDATE
     C                   Z-ADD     PAMT          GTAMT
     C                   MOVE      PSRC          GTSRC
     C                   Z-ADD     PREF          GTREF
     C                   WRITE     GLTRANR
     C     ENDPGM        TAG
     C                   RETURN
