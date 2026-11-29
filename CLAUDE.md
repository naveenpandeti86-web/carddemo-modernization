# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Context

Modernization of AWS CardDemo (COBOL/CICS/VSAM credit card sample app, `aws-samples/aws-mainframe-modernization-carddemo`) to Java 21 + Spring Boot 3 + PostgreSQL. Legacy source is in `legacy-src/` (read-only copy, see `legacy-src/SOURCE.md`). Analysis and plan: `docs/ANALYSIS.md`. Ports 1-5 (sign-on, account view/update, card view/list) were first written from memory; messages are being verified against the real source.

Planned stack: Spring Boot 3.4 (Maven), Spring Data JPA, Flyway, PostgreSQL, Spring Batch (not yet added), React + TypeScript frontend (not yet added), AWS ECS/RDS (not yet added).

## Commands

- Build + test: `mvn -B test`
- Single test: `mvn -B test -Dtest=ZonedTest` (or `-Dtest=ZonedTest#negative`)
- Run app: `mvn spring-boot:run` (needs Postgres; env `DB_URL`, `DB_USER`, `DB_PASSWORD`)

`MigrationTest` and `LegacyLoadTest` need a database: Testcontainers (Docker), or an empty Postgres via env `TEST_DB_URL`/`TEST_DB_USER`/`TEST_DB_PASSWORD`. Otherwise they skip. The cloud sandbox has no Docker but has Postgres 16 binaries in `/usr/lib/postgresql/16/bin`: run `initdb` and `pg_ctl` as user `postgres` in a short path (not the scratchpad; the unix-socket path is too long, so use `-c unix_socket_directories=''` and TCP).

## Architecture

- `legacy/Zoned.java`: COBOL zoned-decimal (signed overpunch) to `BigDecimal`. Money is always `BigDecimal`, never `double`.
- `legacy/FixedWidth.java` + `legacy/LegacyRecords.java`: sequential fixed-width parsing; layouts follow `app/cpy/*.cpy` of the CardDemo repo, and each parser asserts the full record length.
- `legacy/LegacyLoader.java`: loads `app/data/ASCII/*.txt` into Postgres, parents first. Copies of the sample files live in `src/test/resources/legacy` (Apache-2.0, from aws-samples/aws-mainframe-modernization-carddemo).
- `db/migration/V1` (VSAM to tables) and `V2` (daily_tran staging + foreign keys). Flyway owns the schema (`ddl-auto: validate`).

## Known gaps and data quirks

- Upstream sample accounts put the group id (`A000000000`) in the ADDR-ZIP slot, leaving `group_id` blank. Parsed faithfully; the batch interest logic falls back to the `DEFAULT` disclosure group.
- No `sec_user` sample file in `app/data/ASCII`; no `TRANSACT` file loaded.
- `card.cvv_cd` is stored (PCI forbids it); drop before prod. SSN needs encryption at rest.

## Rules

- Develop on branch `claude/init-6o4g01`.
- Keep a legacy-parity test per ported transaction.
