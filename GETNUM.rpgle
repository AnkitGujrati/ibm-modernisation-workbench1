      * GETNUM - Hand out the next number for a document type (ORD, INV, PO)
     FNUMCTL    UF A E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PTYPE             3
     C                   PARM                    PNUM              7 0
     C     PTYPE         CHAIN     NUMCTL                             90
      * First use of this type: start at 1
     C     *IN90         IFEQ      *ON
     C                   MOVE      PTYPE         NCTYPE
     C                   Z-ADD     1             PNUM
     C                   Z-ADD     2             NCNEXT
     C                   WRITE     NUMREC
     C                   ELSE
     C                   Z-ADD     NCNEXT        PNUM
      * Wrap round before the seven digits overflow
     C     NCNEXT        IFGE      9999999
     C                   Z-ADD     1             NCNEXT
     C                   ELSE
     C                   ADD       1             NCNEXT
     C                   ENDIF
     C                   UPDATE    NUMREC
     C                   ENDIF
     C                   RETURN
