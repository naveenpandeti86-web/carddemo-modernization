-- DALYTRAN staging (CVTRA06Y): same layout as transaction; input to the posting batch (CBTRN02C). No FKs: rejects are expected.
CREATE TABLE daily_tran (
  tran_id CHAR(16) PRIMARY KEY, tran_type_cd CHAR(2), tran_cat_cd NUMERIC(4),
  source VARCHAR(10), description VARCHAR(100), amount NUMERIC(11,2) NOT NULL,
  merchant_id NUMERIC(9), merchant_name VARCHAR(50), merchant_city VARCHAR(50), merchant_zip VARCHAR(10),
  card_num CHAR(16) NOT NULL, orig_ts TIMESTAMP, proc_ts TIMESTAMP
);

-- Referential integrity VSAM never enforced. Add only after confirming the sample data satisfies it.
ALTER TABLE transaction_category ADD CONSTRAINT transaction_category_cat_uk UNIQUE (tran_type_cd, tran_cat_cd);
ALTER TABLE tran_cat_balance ADD CONSTRAINT tcb_category_fk
  FOREIGN KEY (tran_type_cd, tran_cat_cd) REFERENCES transaction_category (tran_type_cd, tran_cat_cd);
ALTER TABLE disclosure_group ADD CONSTRAINT dg_category_fk
  FOREIGN KEY (tran_type_cd, tran_cat_cd) REFERENCES transaction_category (tran_type_cd, tran_cat_cd);
ALTER TABLE transaction ADD CONSTRAINT transaction_card_fk FOREIGN KEY (card_num) REFERENCES card (card_num);
ALTER TABLE transaction ADD CONSTRAINT transaction_category_fk
  FOREIGN KEY (tran_type_cd, tran_cat_cd) REFERENCES transaction_category (tran_type_cd, tran_cat_cd);
