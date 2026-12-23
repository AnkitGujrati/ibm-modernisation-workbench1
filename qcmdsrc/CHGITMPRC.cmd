/* CHGITMPRC - Change prices. Command processing program: CHGPRCC */
             CMD        PROMPT('Change item prices')
             PARM       KWD(CLASS) TYPE(*CHAR) LEN(3) MIN(1) +
                          PROMPT('Item class')
             PARM       KWD(PERCENT) TYPE(*DEC) LEN(5 2) +
                          RANGE(-25 25) MIN(1) PROMPT('Percent change')
