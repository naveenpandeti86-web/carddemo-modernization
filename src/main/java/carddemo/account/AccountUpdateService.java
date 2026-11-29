package carddemo.account;

import carddemo.account.AccountViewService.Account;
import carddemo.account.AccountViewService.Customer;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Port of COACTUPC: field validation, optimistic-concurrency check (re-read and compare with what the
 * user was shown), then REWRITE ACCTDAT + CUSTDAT. Messages written from memory of the COBOL.
 */
@Service
public class AccountUpdateService {
    public enum Status {
        UPDATED("Changes committed to database"),
        NO_CHANGE("No change detected with respect to values fetched."),
        CHANGED_BY_OTHER("Record changed by some one else. Please review"),
        NOT_FOUND("Did not find this account in account master file"),
        INVALID(null),
        UNABLE_TO_UPDATE("Update of record failed");
        public final String message;
        Status(String m) { this.message = m; }
    }
    public record Result(Status status, String message) {
        static Result of(Status s) { return new Result(s, s.message); }
        static Result invalid(String m) { return new Result(Status.INVALID, m); }
    }

    private static final Pattern ALPHA = Pattern.compile("[A-Za-z ]+");
    private static final Pattern PHONE = Pattern.compile("\\(\\d{3}\\)\\d{3}-\\d{4}");
    private static final BigDecimal LIMIT_MAX = new BigDecimal("999999999.99");

    private final JdbcTemplate jdbc;
    private final AccountViewService view;
    public AccountUpdateService(JdbcTemplate jdbc, AccountViewService view) { this.jdbc = jdbc; this.view = view; }

    @Transactional
    public Result update(Account origA, Customer origC, Account newA, Customer newC) {
        String err = validate(newA, newC);
        if (err != null) return Result.invalid(err);

        long id = newA.acctId();
        try {
            // lock the rows so the compare-then-write is atomic
            jdbc.query("select 1 from account where acct_id = ? for update", rs -> {}, id);
            var cur = view.view(String.valueOf(id));
            if (cur.status() != AccountViewService.Status.OK) return Result.of(Status.NOT_FOUND);
            if (!norm(cur.account()).equals(norm(origA)) || !norm(cur.customer()).equals(norm(origC)))
                return Result.of(Status.CHANGED_BY_OTHER);
            if (norm(newA).equals(norm(cur.account())) && norm(newC).equals(norm(cur.customer())))
                return Result.of(Status.NO_CHANGE);

            jdbc.update("""
                update account set active_status=?, credit_limit=?, cash_credit_limit=?, curr_bal=?,
                  open_date=?, expiration_date=?, reissue_date=?, curr_cyc_credit=?, curr_cyc_debit=?, group_id=?
                where acct_id=?""",
                newA.activeStatus(), m(newA.creditLimit()), m(newA.cashCreditLimit()), m(newA.currBal()),
                newA.openDate(), newA.expirationDate(), newA.reissueDate(),
                m(newA.currCycCredit()), m(newA.currCycDebit()), newA.groupId(), id);
            jdbc.update("""
                update customer set first_name=?, middle_name=?, last_name=?, addr_line_1=?, addr_line_2=?, addr_line_3=?,
                  addr_state_cd=?, addr_country_cd=?, addr_zip=?, phone_num_1=?, phone_num_2=?, ssn=?, govt_issued_id=?,
                  dob=?, fico_credit_score=?
                where cust_id=?""",
                newC.firstName(), newC.middleName(), newC.lastName(), newC.addr1(), newC.addr2(), newC.addr3(),
                newC.state(), newC.country(), newC.zip(), newC.phone1(), newC.phone2(), newC.ssn(), newC.govtId(),
                newC.dob(), newC.fico(), origC.custId());
            return Result.of(Status.UPDATED);
        } catch (org.springframework.dao.DataAccessException e) {
            return Result.of(Status.UNABLE_TO_UPDATE);
        }
    }

    /** First failing rule wins (COBOL flags every field; the screen shows one message at a time). */
    static String validate(Account a, Customer c) {
        if (a == null || c == null) return "Account and customer details are required";
        if (!"Y".equals(a.activeStatus()) && !"N".equals(a.activeStatus())) return "Account Active Status must be Y or N";
        String e;
        if ((e = money(a.creditLimit(), "Credit Limit")) != null) return e;
        if ((e = money(a.cashCreditLimit(), "Cash Credit Limit")) != null) return e;
        if ((e = money(a.currBal(), "Current Balance")) != null) return e;
        if (a.openDate() == null) return "Open Date must be a valid date";
        if (a.expirationDate() == null) return "Expiry Date must be a valid date";
        if (a.reissueDate() == null) return "Reissue Date must be a valid date";
        if ((e = name(c.firstName(), "First Name", true)) != null) return e;
        if ((e = name(c.middleName(), "Middle Name", false)) != null) return e;
        if ((e = name(c.lastName(), "Last Name", true)) != null) return e;
        if (blank(c.addr1())) return "Address Line 1 must be supplied";
        if (c.state() == null || !c.state().matches("[A-Za-z]{2}")) return "State must be a 2 letter code";
        if (c.country() == null || !c.country().matches("[A-Za-z]{3}")) return "Country must be a 3 letter code";
        if (c.zip() == null || !c.zip().matches("\\d{5}")) return "Zip code must be 5 digits";
        if (c.phone1() == null || !PHONE.matcher(c.phone1()).matches()) return "Phone number must be in format (nnn)nnn-nnnn";
        if (!blank(c.phone2()) && !PHONE.matcher(c.phone2()).matches()) return "Phone number must be in format (nnn)nnn-nnnn";
        if (c.ssn() == null || !c.ssn().matches("\\d{9}")) return "SSN must be 9 digits";
        String p = c.ssn().substring(0, 3);
        if (p.equals("000") || p.equals("666") || p.startsWith("9")) return "SSN must not start with 000, 666 or 900-999";
        if (c.dob() == null || c.dob().isAfter(LocalDate.now())) return "Date of Birth must be a valid date in the past";
        if (c.fico() < 300 || c.fico() > 850) return "FICO score must be between 300 and 850";
        return null;
    }

    private static String money(BigDecimal v, String label) {
        if (v == null) return label + " must be supplied";
        if (v.scale() > 2 && v.stripTrailingZeros().scale() > 2) return label + " must have at most 2 decimals";
        if (v.abs().compareTo(LIMIT_MAX) > 0) return label + " is too large";
        return null;
    }
    private static String name(String s, String label, boolean required) {
        if (blank(s)) return required ? label + " must be supplied" : null;
        return ALPHA.matcher(s).matches() ? null : label + " can have alphabets only";
    }
    private static boolean blank(String s) { return s == null || s.isBlank(); }
    private static BigDecimal m(BigDecimal v) { return v.setScale(2); }

    /** Canonical form for comparison: money at scale 2, strings trimmed (VSAM fields are space padded). */
    private static Account norm(Account a) {
        return new Account(a.acctId(), t(a.activeStatus()), n(a.currBal()), n(a.creditLimit()), n(a.cashCreditLimit()),
                a.openDate(), a.expirationDate(), a.reissueDate(), n(a.currCycCredit()), n(a.currCycDebit()), t(a.groupId()));
    }
    private static Customer norm(Customer c) {
        return new Customer(c.custId(), t(c.firstName()), t(c.middleName()), t(c.lastName()), t(c.addr1()), t(c.addr2()),
                t(c.addr3()), t(c.state()), t(c.country()), t(c.zip()), t(c.phone1()), t(c.phone2()), t(c.ssn()),
                t(c.govtId()), c.dob(), c.fico());
    }
    private static String t(String s) { return s == null ? "" : s.strip(); }
    private static BigDecimal n(BigDecimal v) { return v == null ? null : v.setScale(2, java.math.RoundingMode.UNNECESSARY); }
}
