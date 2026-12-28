# Java target

These are working assumptions until someone decides otherwise. Change this file and the java-builder follows it.

- Java 17, Maven, JUnit 4.13.2 (chosen so tests also run without Maven, see `tools/java-check.sh`), H2 2.2.224 for database tests. One Maven project per set in `java/<set>/`.
- Plain Java with constructor injection; no framework yet, so Spring Boot can be added without rewriting the rules.
- Package `com.workbench.<set>`.
- Amounts are `BigDecimal` with the scale of the RPG field. Dates stored as numbers become `LocalDate` at the edge.
- One repository interface per table, with an in-memory version for fast tests and a JDBC version in standard SQL for Db2 for i. The JDBC version is tested on H2, an in-memory SQL database; it has not run on Db2 for i.
- Table and column names are those of the DDS. Row access that RPG locks uses `SELECT ... FOR UPDATE` inside the transaction.
- One small command-line entry point per set reads tables from CSV files, runs a step and writes the tables back, so the Java can be compared with the RPG source on the same data. For screen programs it also replays a script of screen input and writes down every screen shown, as `AttendanceCli session` does; the dashboard needs this.
- Screens: only the logic behind the screen, as a service with request and result records. No web page yet.
- Reports: a method that returns the lines and totals. Layout comes later.
- Every update that belongs together runs through one `UnitOfWork` interface, so that it can be one database transaction.
