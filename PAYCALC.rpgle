      * PAYCALC - Weekly pay from approved time cards
     FTIMECARD  UF   E           K DISK
     FEMPMAST   IF   E           K DISK
     FPAYHIST   O    E             DISK
     D Gross           S              9P 2
     D Tax             S              9P 2
     D OtPay           S              9P 2
     C     *ENTRY        PLIST
     C                   PARM                    PWEEK             6 0
     C     *LOVAL        SETLL     TIMECARD
     C                   READ      TIMECARD                               90
     C     *IN90         DOWEQ     *OFF
     C     TCWEEK        IFEQ      PWEEK
     C     TCSTAT        ANDEQ     'A'
     C     TCEMPN        CHAIN     EMPMAST                            91
     C     *IN91         IFEQ      *OFF
     C     EMSTAT        ANDEQ     'A'
     C                   EXSR      CALC
     C                   EXSR      TAXES
     C                   EXSR      WRTPAY
     C                   ELSE
     C                   MOVE      'E'           TCSTAT
     C                   ENDIF
     C                   UPDATE    TIMEREC
     C                   ENDIF
     C                   READ      TIMECARD                               90
     C                   ENDDO
     C                   SETON                                        LR
     C                   RETURN
      * Salaried staff get a 52nd of salary; hourly get time and a half
     C     CALC          BEGSR
     C     EMTYPE        IFEQ      'S'
     C     EMSAL         DIV(H)    52            GROSS
     C                   ELSE
     C     TCHRS         MULT(H)   EMRATE        GROSS
     C                   EVAL(H)   OtPay = TCOT * EMRATE * 1.5
     C                   ADD       OTPAY         GROSS
     C                   ENDIF
     C                   ENDSR
      * Weekly tax bands: 0 to 300 free, then 20 percent, 40 above 1000
     C     TAXES         BEGSR
     C                   SELECT
     C     GROSS         WHENLE    300
     C                   Z-ADD     0             TAX
     C     GROSS         WHENLE    1000
     C                   EVAL(H)   Tax = (Gross - 300) * 0.20
     C                   OTHER
     C                   EVAL(H)   Tax = 140 + (Gross - 1000) * 0.40
     C                   ENDSL
     C                   ENDSR
     C     WRTPAY        BEGSR
     C                   Z-ADD     TCEMPN        PYEMPN
     C                   Z-ADD     PWEEK         PYWEEK
     C                   Z-ADD     GROSS         PYGROS
     C                   Z-ADD     TAX           PYTAX
     C     GROSS         SUB       TAX           PYNET
     C                   WRITE     PAYREC
     C                   MOVE      'P'           TCSTAT
     C                   ENDSR
