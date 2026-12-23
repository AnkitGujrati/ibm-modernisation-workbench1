# Java target

These are working assumptions until someone decides otherwise. Change this file and the java-builder follows it.

- Java 17, Maven, JUnit 5. One Maven project per set in `java/<set>/`.
- Plain Java with constructor injection; no framework yet, so Spring Boot can be added without rewriting the rules.
- Package `com.workbench.<set>`.
- Amounts are `BigDecimal` with the scale of the RPG field. Dates stored as numbers become `LocalDate` at the edge.
- One repository interface per table, with an in-memory version for tests. The Db2 for i version (JDBC) comes later.
- Screens: only the logic behind the screen, as a service with request and result records. No web page yet.
- Reports: a method that returns the lines and totals. Layout comes later.
- Every update that belongs together runs through one `UnitOfWork` interface, so that it can be one database transaction.
