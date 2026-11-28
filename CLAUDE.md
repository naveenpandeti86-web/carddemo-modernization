# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Context

Modernization of AWS CardDemo (COBOL/CICS/VSAM credit card sample app, `aws-samples/aws-mainframe-modernization-carddemo`) to Java 21 + Spring Boot 3 + PostgreSQL. The legacy source is NOT in this repo; schema mappings were written from memory of the copybooks and need checking against the real source.

Planned stack: Spring Boot 3.4 (Maven), Spring Data JPA, Flyway, PostgreSQL, Spring Batch (not yet added), React + TypeScript frontend (not yet added), AWS ECS/RDS (not yet added).

## Commands

- Build + test: `mvn -B test`
- Single test: `mvn -B test -Dtest=ZonedTest` (or `-Dtest=ZonedTest#negative`)
- Run app: `mvn spring-boot:run` (needs Postgres; env `DB_URL`, `DB_USER`, `DB_PASSWORD`)

`MigrationTest` uses Testcontainers and is skipped when Docker is unavailable (as in the cloud sandbox), so migrations are not verified there.

## Architecture

- `src/main/java/carddemo/legacy/Zoned.java`: decodes COBOL zoned-decimal (signed overpunch) into `BigDecimal`. Money is always `BigDecimal`, never `double`.
- `src/main/resources/db/migration/V1__vsam_to_postgres.sql`: VSAM KSDS to relational tables. Flyway owns the schema (`ddl-auto: validate`).
- Known gaps: no foreign keys on `transaction`/`tran_cat_balance`/`disclosure_group`, no `DALYTRAN` staging table, CVV is stored (must be dropped before prod).

## Rules

- Develop on branch `claude/init-6o4g01`.
- Keep a legacy-parity test per ported transaction.
