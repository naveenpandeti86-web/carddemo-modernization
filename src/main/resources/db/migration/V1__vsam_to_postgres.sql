-- VSAM KSDS -> Postgres. Source copybooks in app/cpy of aws-samples/aws-mainframe-modernization-carddemo.
-- S9(n)V99 -> NUMERIC(n+2,2); PIC X(10) dates -> DATE; FILLER dropped.

CREATE TABLE sec_user (            -- CSUSR01Y / USRSEC
  usr_id    VARCHAR(8) PRIMARY KEY,
  fname     VARCHAR(20) NOT NULL,
  lname     VARCHAR(20) NOT NULL,
  pwd       VARCHAR(100) NOT NULL, -- legacy is 8-char plaintext; widened to hold a hash
  usr_type  CHAR(1)     NOT NULL   -- A=admin, U=user
);

CREATE TABLE customer (            -- CVCUS01Y / CUSTDAT
  cust_id            NUMERIC(9) PRIMARY KEY,
  first_name         VARCHAR(25), middle_name VARCHAR(25), last_name VARCHAR(25),
  addr_line_1        VARCHAR(50), addr_line_2 VARCHAR(50), addr_line_3 VARCHAR(50),
  addr_state_cd      CHAR(2), addr_country_cd CHAR(3), addr_zip VARCHAR(10),
  phone_num_1        VARCHAR(15), phone_num_2 VARCHAR(15),
  ssn                CHAR(9),             -- CHAR keeps leading zeros; encrypt at rest
  govt_issued_id     VARCHAR(20),
  dob                DATE,
  eft_account_id     VARCHAR(10),
  pri_card_holder    CHAR(1),
  fico_credit_score  NUMERIC(3)
);

CREATE TABLE account (             -- CVACT01Y / ACCTDAT
  acct_id            NUMERIC(11) PRIMARY KEY,
  active_status      CHAR(1) NOT NULL,
  curr_bal           NUMERIC(12,2) NOT NULL,
  credit_limit       NUMERIC(12,2) NOT NULL,
  cash_credit_limit  NUMERIC(12,2) NOT NULL,
  open_date          DATE, expiration_date DATE, reissue_date DATE,
  curr_cyc_credit    NUMERIC(12,2) NOT NULL,
  curr_cyc_debit     NUMERIC(12,2) NOT NULL,
  addr_zip           VARCHAR(10),
  group_id           VARCHAR(10)
);

CREATE TABLE card (                -- CVACT02Y / CARDDAT
  card_num        CHAR(16) PRIMARY KEY,
  acct_id         NUMERIC(11) NOT NULL REFERENCES account,
  cvv_cd          CHAR(3)     NOT NULL,   -- CHAR keeps leading zeros; PCI forbids storing CVV, drop before prod
  embossed_name   VARCHAR(50),
  expiration_date DATE,
  active_status   CHAR(1) NOT NULL
);
CREATE INDEX card_acct_idx ON card(acct_id);   -- CARDAIX alternate index

CREATE TABLE card_xref (           -- CVACT03Y / CARDXREF
  card_num CHAR(16) PRIMARY KEY REFERENCES card,
  cust_id  NUMERIC(9)  NOT NULL REFERENCES customer,
  acct_id  NUMERIC(11) NOT NULL REFERENCES account
);
CREATE INDEX card_xref_acct_idx ON card_xref(acct_id);  -- CXACAIX

CREATE TABLE transaction_type (    -- CVTRA03Y / TRANTYPE
  tran_type CHAR(2) PRIMARY KEY, description VARCHAR(50) NOT NULL
);
CREATE TABLE transaction_category (-- CVTRA04Y / TRANCATG
  tran_type_cd CHAR(2) REFERENCES transaction_type, tran_cat_cd NUMERIC(4),
  description VARCHAR(50) NOT NULL, PRIMARY KEY (tran_type_cd, tran_cat_cd)
);
CREATE TABLE disclosure_group (    -- CVTRA02Y / DISCGRP
  acct_group_id VARCHAR(10), tran_type_cd CHAR(2), tran_cat_cd NUMERIC(4),
  int_rate NUMERIC(6,2) NOT NULL, PRIMARY KEY (acct_group_id, tran_type_cd, tran_cat_cd)
);
CREATE TABLE tran_cat_balance (    -- CVTRA01Y / TCATBALF
  acct_id NUMERIC(11) REFERENCES account, tran_type_cd CHAR(2), tran_cat_cd NUMERIC(4),
  balance NUMERIC(11,2) NOT NULL, PRIMARY KEY (acct_id, tran_type_cd, tran_cat_cd)
);
CREATE TABLE transaction (         -- CVTRA05Y / TRANSACT
  tran_id CHAR(16) PRIMARY KEY, tran_type_cd CHAR(2), tran_cat_cd NUMERIC(4),
  source VARCHAR(10), description VARCHAR(100), amount NUMERIC(11,2) NOT NULL,
  merchant_id NUMERIC(9), merchant_name VARCHAR(50), merchant_city VARCHAR(50), merchant_zip VARCHAR(10),
  card_num CHAR(16) NOT NULL, orig_ts TIMESTAMP, proc_ts TIMESTAMP
);
CREATE INDEX transaction_card_idx ON transaction(card_num);
