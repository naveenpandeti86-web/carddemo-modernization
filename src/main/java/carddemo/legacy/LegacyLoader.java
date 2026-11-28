package carddemo.legacy;

import carddemo.legacy.LegacyRecords.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import org.springframework.jdbc.core.JdbcTemplate;

/** Loads the CardDemo ASCII sample files (app/data/ASCII) into the Postgres schema, parents before children. */
public final class LegacyLoader {
    private final JdbcTemplate jdbc;

    public LegacyLoader(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** @return rows loaded per table, in load order */
    public Map<String, Integer> load(Path dir) throws IOException {
        Map<String, Integer> counts = new LinkedHashMap<>();

        counts.put("transaction_type", insert(read(dir, "trantype.txt", TransactionType::parse),
                "insert into transaction_type(tran_type, description) values (?,?)",
                t -> new Object[]{t.type(), t.description()}));

        counts.put("transaction_category", insert(read(dir, "trancatg.txt", TransactionCategory::parse),
                "insert into transaction_category(tran_type_cd, tran_cat_cd, description) values (?,?,?)",
                t -> new Object[]{t.typeCd(), t.catCd(), t.description()}));

        counts.put("customer", insert(read(dir, "custdata.txt", Customer::parse),
                "insert into customer(cust_id, first_name, middle_name, last_name, addr_line_1, addr_line_2, addr_line_3,"
                        + " addr_state_cd, addr_country_cd, addr_zip, phone_num_1, phone_num_2, ssn, govt_issued_id, dob,"
                        + " eft_account_id, pri_card_holder, fico_credit_score) values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                c -> new Object[]{c.id(), c.firstName(), c.middleName(), c.lastName(), c.addr1(), c.addr2(), c.addr3(),
                        c.stateCd(), c.countryCd(), c.zip(), c.phone1(), c.phone2(), c.ssn(), c.govtIssuedId(), c.dob(),
                        c.eftAccountId(), c.priCardHolder(), c.ficoScore()}));

        counts.put("account", insert(read(dir, "acctdata.txt", Account::parse),
                "insert into account(acct_id, active_status, curr_bal, credit_limit, cash_credit_limit, open_date,"
                        + " expiration_date, reissue_date, curr_cyc_credit, curr_cyc_debit, addr_zip, group_id)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?)",
                a -> new Object[]{a.id(), a.activeStatus(), a.currBal(), a.creditLimit(), a.cashCreditLimit(),
                        a.openDate(), a.expirationDate(), a.reissueDate(), a.currCycCredit(), a.currCycDebit(),
                        a.addrZip(), a.groupId()}));

        counts.put("card", insert(read(dir, "carddata.txt", Card::parse),
                "insert into card(card_num, acct_id, cvv_cd, embossed_name, expiration_date, active_status) values (?,?,?,?,?,?)",
                c -> new Object[]{c.cardNum(), c.acctId(), c.cvv(), c.embossedName(), c.expirationDate(), c.activeStatus()}));

        counts.put("card_xref", insert(read(dir, "cardxref.txt", Xref::parse),
                "insert into card_xref(card_num, cust_id, acct_id) values (?,?,?)",
                x -> new Object[]{x.cardNum(), x.custId(), x.acctId()}));

        counts.put("disclosure_group", insert(read(dir, "discgrp.txt", DisclosureGroup::parse),
                "insert into disclosure_group(acct_group_id, tran_type_cd, tran_cat_cd, int_rate) values (?,?,?,?)",
                d -> new Object[]{d.groupId(), d.typeCd(), d.catCd(), d.intRate()}));

        counts.put("tran_cat_balance", insert(read(dir, "tcatbal.txt", CategoryBalance::parse),
                "insert into tran_cat_balance(acct_id, tran_type_cd, tran_cat_cd, balance) values (?,?,?,?)",
                b -> new Object[]{b.acctId(), b.typeCd(), b.catCd(), b.balance()}));

        counts.put("daily_tran", insert(read(dir, "dailytran.txt", Tran::parse),
                "insert into daily_tran(tran_id, tran_type_cd, tran_cat_cd, source, description, amount, merchant_id,"
                        + " merchant_name, merchant_city, merchant_zip, card_num, orig_ts, proc_ts)"
                        + " values (?,?,?,?,?,?,?,?,?,?,?,?,?)",
                t -> new Object[]{t.id(), t.typeCd(), t.catCd(), t.source(), t.description(), t.amount(), t.merchantId(),
                        t.merchantName(), t.merchantCity(), t.merchantZip(), t.cardNum(), t.origTs(), t.procTs()}));

        return counts;
    }

    /** Parses every non-empty line of a data file. Package-visible so tests can parse without a database. */
    public static <T> List<T> read(Path dir, String file, Function<String, T> parser) throws IOException {
        return Files.readAllLines(dir.resolve(file), StandardCharsets.ISO_8859_1).stream()
                .filter(l -> !l.isBlank())
                .map(parser)
                .toList();
    }

    private <T> int insert(List<T> rows, String sql, Function<T, Object[]> args) {
        jdbc.batchUpdate(sql, rows.stream().map(args).toList());
        return rows.size();
    }
}
