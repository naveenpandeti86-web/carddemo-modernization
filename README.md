# Carddemo Mainframe Modernization

Port of AWS CardDemo (COBOL/CICS/VSAM) to Java 21 + Spring Boot + PostgreSQL.
Source: https://github.com/aws-samples/aws-mainframe-modernization-carddemo

## Plan
1. Data layer: VSAM -> Postgres (`src/main/resources/db/migration`), zoned-decimal decoding (`carddemo.legacy.Zoned`) **in progress**
2. Sign-on (COSGN00C) as REST
3. Account, card, transaction slices
4. Batch jobs via Spring Batch
5. BMS screens last

Rule: every COBOL program gets a parity test.

## Run
`mvn test`
