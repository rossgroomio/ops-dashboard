---
paths:
  - "src/main/java/**"
  - "src/main/resources/db/**"
  - "src/main/resources/*.properties"
  - "src/test/java/**"
  - "tools/make_seed.py"
---

# Backend and data rules

- Plain SQL through Spring JDBC (`NamedParameterJdbcTemplate`, named `:params`); no JPA or Hibernate. Responses are Java records (see `Kpis`, `Vendor`).
- "Today" always comes from the injected `Clock` bean (`ClockConfig.java`): use `LocalDate.now(clock)`, never `LocalDate.now()`. Default ranges are "the last 30 days ending today", resolved in `DateRange`.
- The API is read-only: `GET` endpoints under `/api` only.
- Schema changes go in a new Flyway migration (`V3__...sql`); never edit `V1__schema.sql` or `V2__seed.sql` once applied.
- Seed data is generated: change `tools/make_seed.py` and re-run `python3 tools/make_seed.py`; never hand-edit `V2__seed.sql`.
- SQL must run on both PostgreSQL 16 and H2 in PostgreSQL mode; the tests only exercise H2.
