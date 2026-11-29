package carddemo.account;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/** Port of COACTVWC: validate acct id, read XREF (by account), ACCTDAT, CUSTDAT. Read-only. */
@Service
public class AccountViewService {
    public enum Status {
        OK(null),
        ID_REQUIRED("Account number not provided"),
        ID_INVALID("Account Filter must be a non-zero 11 digit number"),
        XREF_NOT_FOUND("Did not find this account in account cross reference file"),
        ACCT_NOT_FOUND("Did not find this account in account master file"),
        CUST_NOT_FOUND("Did not find associated customer in master file"),
        UNABLE_TO_READ("Error reading account data");
        public final String message;
        Status(String m) { this.message = m; }
    }

    public record Account(long acctId, String activeStatus, BigDecimal currBal, BigDecimal creditLimit,
                          BigDecimal cashCreditLimit, LocalDate openDate, LocalDate expirationDate,
                          LocalDate reissueDate, BigDecimal currCycCredit, BigDecimal currCycDebit, String groupId) {}
    public record Customer(long custId, String firstName, String middleName, String lastName,
                           String addr1, String addr2, String addr3, String state, String country, String zip,
                           String phone1, String phone2, String ssn, String govtId, LocalDate dob, int fico) {}
    public record View(Status status, Account account, Customer customer) {
        static View fail(Status s) { return new View(s, null, null); }
    }

    private final JdbcTemplate jdbc;
    public AccountViewService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public View view(String rawId) {
        if (rawId == null || rawId.isBlank()) return View.fail(Status.ID_REQUIRED);
        String s = rawId.strip();
        // COBOL: IS NUMERIC on PIC X(11) and not zero -> digits only, max 11
        if (!s.matches("\\d{1,11}") || Long.parseLong(s) == 0) return View.fail(Status.ID_INVALID);
        long id = Long.parseLong(s);
        try {
            List<Long> cust = jdbc.queryForList(
                    "select cust_id from card_xref where acct_id = ? order by card_num limit 1", Long.class, id);
            if (cust.isEmpty()) return View.fail(Status.XREF_NOT_FOUND);

            List<Account> a = jdbc.query("select * from account where acct_id = ?", (rs, i) -> new Account(
                    rs.getLong("acct_id"), rs.getString("active_status"), rs.getBigDecimal("curr_bal"),
                    rs.getBigDecimal("credit_limit"), rs.getBigDecimal("cash_credit_limit"),
                    d(rs.getDate("open_date")), d(rs.getDate("expiration_date")), d(rs.getDate("reissue_date")),
                    rs.getBigDecimal("curr_cyc_credit"), rs.getBigDecimal("curr_cyc_debit"),
                    rs.getString("group_id")), id);
            if (a.isEmpty()) return View.fail(Status.ACCT_NOT_FOUND);

            List<Customer> c = jdbc.query("select * from customer where cust_id = ?", (rs, i) -> new Customer(
                    rs.getLong("cust_id"), rs.getString("first_name"), rs.getString("middle_name"),
                    rs.getString("last_name"), rs.getString("addr_line_1"), rs.getString("addr_line_2"),
                    rs.getString("addr_line_3"), rs.getString("addr_state_cd"), rs.getString("addr_country_cd"),
                    rs.getString("addr_zip"), rs.getString("phone_num_1"), rs.getString("phone_num_2"),
                    rs.getString("ssn"), rs.getString("govt_issued_id"), d(rs.getDate("dob")),
                    rs.getInt("fico_credit_score")), cust.get(0));
            if (c.isEmpty()) return View.fail(Status.CUST_NOT_FOUND);
            return new View(Status.OK, a.get(0), c.get(0));
        } catch (DataAccessException e) {
            return View.fail(Status.UNABLE_TO_READ);
        }
    }

    private static LocalDate d(java.sql.Date x) { return x == null ? null : x.toLocalDate(); }
}
