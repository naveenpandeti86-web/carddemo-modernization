# Analysis and plan

Source: `legacy-src/` (CardDemo commit 59cc6c2, Apache-2.0). 31 COBOL programs, 19.5k lines, 17 BMS maps, 38 JCL, 30 copybooks. Optional modules (`app-authorization-ims-db2-mq`, `app-transaction-type-db2`, `app-vsam-mq`) are out of scope.

## Inventory

### Online (CICS, 22 transactions in `csd`)
| Txn | Program | Lines | Files | Status |
|---|---|---|---|---|
| CC00 | COSGN00C sign-on | 260 | USRSEC | ported, messages verified |
| CM00 / CA00 | COMEN01C / COADM01C menus | 308 / 288 | - | not ported (XCTL routing only) |
| CAVW | COACTVWC | 941 | ACCT, CXACAIX, CUST | ported, **unverified** |
| CAUP | COACTUPC | 4236 | ACCT, CXACAIX, CUST | ported, **unverified** |
| CCLI | COCRDLIC | 1459 | CARDDAT | ported, **drift found** |
| CCDL | COCRDSLC | 887 | CARDDAT, CARDAIX | ported, **drift found** |
| CCUP | COCRDUPC | 1560 | CARDDAT | next |
| CT00 / CT01 / CT02 | COTRN00C / 01C / 02C | 699 / 330 / 783 | TRANSACT, CCXREF, CXACAIX | not ported |
| CB00 | COBIL00C bill payment | 572 | ACCT, CXACAIX, TRANSACT | not ported |
| CR00 | CORPT00C report request | 649 | - (submits batch job) | not ported |
| CU00-CU03 | COUSR00C-03C user admin | 695 / 299 / 414 / 359 | USRSEC | not ported |
| CDV1 | COCRDSEC | - | - | in CSD, **no source in repo** |
| - | CSUTLDTC date check (called by CORPT00C, COTRN02C) | 157 | - | not ported |

### Batch (JCL in `app/jcl`)
| Program | Lines | Reads / writes | Notes |
|---|---|---|---|
| CBTRN02C | 731 | DALYTRAN, XREF, ACCT, TCATBAL, TRANSACT, DALYREJS | **core**: posts daily txns, updates balances |
| CBACT04C | 652 | TCATBAL, XREF, DISCGRP, ACCT, TRANSACT | **core**: interest calc; DEFAULT disclosure group fallback |
| CBTRN03C | 649 | TRANSACT, XREF, TRANTYPE, TRANCATG, DATEPARM | report |
| CBSTM03A/B | 924 / 230 | STMT/HTML out; ACCT, CUST, XREF, TRNX | statements, B is a called file-IO module |
| CBTRN01C | 494 | DALYTRAN verify against XREF/ACCT/CARD | validation pass |
| CBEXPORT / CBIMPORT | 582 / 487 | multi-record export file | migration utilities, low value |
| CBACT01C-03C, CBCUS01C | 178-430 | sequential dump readers | skip (replaced by SQL) |
| COBSWAIT | 41 | MVSWAIT | skip |

Batch chain (JCL): POSTTRAN (CBTRN02C) -> INTCALC (CBACT04C) -> COMBTRAN (merge) -> CREASTMT (CBSTM03A) / TRANREPT (CBTRN03C).

## Findings: ports written from memory vs real source

Checked against `legacy-src`:
- COSGN00C: all 5 messages match.
- COCRDLIC: account/card filter messages match. Mismatches: no-records text is `NO RECORDS FOUND FOR THIS SEARCH CONDITION.` (uppercase, with period); real end-of-list message `NO MORE RECORDS TO SHOW` is missing; file errors use a `File Error:` format, not mine. Not yet checked: selection handling (S/U), non-admin scoping, filter-on-read behaviour (`9500-FILTER-RECORDS`).
- COCRDSLC: mismatches. Real messages: `Account number must be a non zero 11 digit number`, `Card number if supplied must be a 16 digit number`, `Did not find this account in cards database` (separate from `Did not find cards for this search condition`).
- COACTVWC, COACTUPC: not yet compared (COACTUPC is 4.2k lines, highest risk).

## Plan

1. **Parity pass on shipped ports** (small, do first): fix the diffs above, read COACTVWC/COACTUPC/COCRDLIC against the code, add test cases for each difference.
2. **Batch core before more screens**: CBTRN02C, then CBACT04C (Spring Batch, COMP-3 rounding tests, DEFAULT group fallback), then CBTRN01C. Everything else (transactions, bill pay, statements) depends on posted data being right.
3. **Remaining online**: COCRDUPC, COTRN00C/01C/02C + CSUTLDTC, COBIL00C, COUSR00C-03C, menus last.
4. **Batch outputs**: CBTRN03C report, CBSTM03A/B statements, CORPT00C (becomes an async job request).
5. **Cross-cutting**: auth/session for the REST layer (COMMAREA replacement), PCI/SSN items from CLAUDE.md, React frontend, AWS.

## Open questions
- COCRDSEC (CDV1) is in the CSD but its source is absent: confirm whether it is needed.
- Does COCRDLIC restrict non-admin users to their own account? Read the program before relying on the list port.
- Transaction ids and BMS field edits (map-level validation) are not modelled yet.
