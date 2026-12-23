      * CUSTBAL - Add an amount (may be negative) to the customer balance
     FCUSTMAST  UF   E           K DISK
     C     *ENTRY        PLIST
     C                   PARM                    PCUST             7 0
     C                   PARM                    PAMT             11 2
     C     PCUST         CHAIN     CUSTMAST                           90
     C     *IN90         IFEQ      *OFF
     C                   ADD       PAMT          CMBAL
     C                   UPDATE    CUSTREC
     C                   ELSE
     C                   CALL      'ERRLOGR'
     C                   PARM      'CUSTBAL'     EPGM             10
     C                   PARM      'CNF'         ECODE             3
     C                   PARM      'NO CUSTOMER' ETEXT            50
     C                   ENDIF
     C                   RETURN
