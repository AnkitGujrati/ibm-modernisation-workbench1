/* RCVPO - Receive goods. Command processing program: RCVPOC */
             CMD        PROMPT('Receive goods')
             PARM       KWD(PONO) TYPE(*DEC) LEN(7 0) MIN(1) +
                          PROMPT('Purchase order')
             PARM       KWD(LINE) TYPE(*DEC) LEN(3 0) MIN(1) +
                          PROMPT('Line number')
             PARM       KWD(QTY) TYPE(*DEC) LEN(7 0) RANGE(1 9999999) +
                          MIN(1) PROMPT('Quantity received')
