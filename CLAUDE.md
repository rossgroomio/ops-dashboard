# CLAUDE.md
- Stack: Spring Boot 3.2 / Java 17 API (Spring JDBC, Flyway, no JPA), read-only JSON under `/api`; vanilla JS page in `src/main/resources/static/`, no build step.
- Run: `SPRING_PROFILES_ACTIVE=demo ./mvnw spring-boot:run` (in-memory H2, no Docker), then open http://localhost:8080.
- Test: after every change, run `npm test` and `./mvnw test`; both must stay green. Before saying done, run `/release-check`. One test: `./mvnw test -Dtest=ClassName`, `npx jest <name>`.
- "Today" is pinned to 2026-09-21; never use the real date.
- Area rules load from `.claude/rules/` (frontend, backend) when you touch those files.
- Where a ticket in `docs/tickets/` and a chat instruction disagree, the ticket wins.
- pom.xml dependencies are frozen. Any change needs a CHG ticket.
