# RPG IV behaviour that Java does not copy by itself

Check each of these before calling a rule or a method finished.

| RPG | What happens | Java |
| --- | --- | --- |
| `(H)` on an operation | Rounds half away from zero to the scale of the result | `setScale(n, RoundingMode.HALF_UP)` |
| No `(H)` | Extra decimals are cut off | `setScale(n, RoundingMode.DOWN)` |
| Several operations in a row | Each stores its result in a field, so each one rounds or cuts | Round at the same points, not once at the end |
| One `EVAL` expression | Only the final result is rounded; intermediate results keep more digits, up to the compiler's precision rules | Compute exactly, then round once. A division inside a longer expression needs its precision checked |
| Fixed-format `ADD`, `Z-ADD`, `MULT` with a result too large | High digits are lost without an error, by default (`TRUNCNBR(*YES)`) | Decide: check the limit and fail, or reproduce. Always raise it as a question |
| `EVAL` with a result too large | Run-time error RNX0103 | Throw |
| `CHAIN` finds nothing | Input fields keep the values of the last record read | Never reuse the old object by accident; check whether later code reads those fields |
| `READE` or `READ` at the end | Same: fields keep their last values | Same |
| Character compare | Shorter value is padded with blanks | Strip trailing blanks before comparing |
| `MOVE` / `MOVEL` | Right or left aligned, rest of the target is kept unless `(P)` | Work out the resulting text |
| Global fields | Keep their value between subroutines, and between calls if LR is not on | Pass values explicitly; ask whether callers rely on it |
| Read of an update file | Locks the record until update, unlock or the next read | Transaction with row lock or a version check |
| Several `UPDATE` and `WRITE` without commit | A failure leaves some done and some not | Raise as a question; one transaction is the usual answer |
| `OFLIND` indicator | Set by the system at page overflow | Page handling belongs in the report layer |
| `*DATE` | Job date with four-digit year, in the `DATEDIT` format; the job date can differ from today | Inject a business date, not `LocalDate.now()` |
