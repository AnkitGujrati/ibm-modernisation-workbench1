/* TRFSTK - Move stock. Command processing program: TRFSTKC */
             CMD        PROMPT('Move stock between warehouses')
             PARM       KWD(ITEM) TYPE(*CHAR) LEN(15) MIN(1) +
                          PROMPT('Item number')
             PARM       KWD(FROMWHS) TYPE(*CHAR) LEN(3) MIN(1) +
                          PROMPT('From warehouse')
             PARM       KWD(TOWHS) TYPE(*CHAR) LEN(3) MIN(1) +
                          PROMPT('To warehouse')
             PARM       KWD(QTY) TYPE(*DEC) LEN(7 0) RANGE(1 9999999) +
                          MIN(1) PROMPT('Quantity')
