package carddemo.account;

import static carddemo.account.AccountUpdateService.Status.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import carddemo.account.AccountViewService.Account;
import carddemo.account.AccountViewService.Customer;
import java.math.BigDecimal;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Legacy-parity test for COACTUPC. DB: env TEST_DB_URL (empty DB) else Testcontainers else skipped. */
class AccountUpdateParityTest {

    @Test void updateOutcomes() {
        PostgreSQLContainer<?> pg = null;
        DataSource ds = null;
        try {
            String url = System.getenv("TEST_DB_URL");
            if (url != null) {
                ds = new DriverManagerDataSource(url, System.getenv("TEST_DB_USER"), System.getenv("TEST_DB_PASSWORD"));
            } else {
                assumeTrue(DockerClientFactory.instance().isDockerAvailable(), "no TEST_DB_URL and no Docker");
                pg = new PostgreSQLContainer<>("postgres:16-alpine");
                pg.start();
                ds = new DriverManagerDataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
            }
            Flyway.configure().dataSource(ds).load().migrate();
            JdbcTemplate j = new JdbcTemplate(ds);
            j.update("""
                insert into customer values (1,'Ann','Q','Lee','1 Main St',null,null,'NC','USA','12345',
                  '(111)222-3333',null,'012345678','ID1','1980-02-03','EFT',  'Y',750)""");
            j.update("insert into account values (10000000001,'Y',-123.45,5000.00,1000.00,'2020-01-31','2030-01-31','2025-01-31',10.10,20.20,null,'A000000000')");
            j.update("insert into card values ('4111111111111111',10000000001,'123','ANN LEE','2030-01-31','Y')");
            j.update("insert into card_xref values ('4111111111111111',1,10000000001)");
            var view = new AccountViewService(j);
            var svc = new AccountUpdateService(j, view);

            var v = view.view("10000000001");
            Account a = v.account();
            Customer cu = v.customer();

            assertEquals(NO_CHANGE, svc.update(a, cu, a, cu).status());

            // validation
            assertInvalid(svc, a, cu, withStatus(a, "X"), cu, "Account Active Status must be Y or N");
            assertInvalid(svc, a, cu, a, cust(cu, "first", "An1"), "First Name can have alphabets only");
            assertInvalid(svc, a, cu, a, cust(cu, "first", ""), "First Name must be supplied");
            assertInvalid(svc, a, cu, a, cust(cu, "ssn", "666123456"), "SSN must not start with 000, 666 or 900-999");
            assertInvalid(svc, a, cu, a, cust(cu, "ssn", "12345"), "SSN must be 9 digits");
            assertInvalid(svc, a, cu, a, cust(cu, "phone", "1112223333"), "Phone number must be in format (nnn)nnn-nnnn");
            assertInvalid(svc, a, cu, a, cust(cu, "zip", "1234"), "Zip code must be 5 digits");
            assertInvalid(svc, a, cu, a, cust(cu, "fico", "900"), "FICO score must be between 300 and 850");
            assertInvalid(svc, a, cu, a, cust(cu, "dob", "2999-01-01"), "Date of Birth must be a valid date in the past");

            // good update; money scale and SSN leading zero survive; sibling columns untouched
            Account a2 = new Account(a.acctId(), "N", new BigDecimal("-1.5"), new BigDecimal("7000"), a.cashCreditLimit(),
                    a.openDate(), a.expirationDate(), a.reissueDate(), a.currCycCredit(), a.currCycDebit(), a.groupId());
            Customer c2 = cust(cu, "last", "Smith");
            assertEquals(UPDATED, svc.update(a, cu, a2, c2).status());
            var after = view.view("10000000001");
            assertEquals("N", after.account().activeStatus());
            assertEquals(new BigDecimal("-1.50"), after.account().currBal());
            assertEquals(new BigDecimal("7000.00"), after.account().creditLimit());
            assertEquals("Smith", after.customer().lastName());
            assertEquals("012345678", after.customer().ssn());
            assertEquals("EFT", j.queryForObject("select eft_account_id from customer where cust_id=1", String.class).trim());

            // stale view: 'a'/'cu' are now old -> someone else changed it
            assertEquals(CHANGED_BY_OTHER, svc.update(a, cu, a2, cust(cu, "last", "Jones")).status());
            assertEquals("Smith", view.view("10000000001").customer().lastName());   // nothing written

            // unknown account
            Account ghost = new Account(10000000999L, "Y", BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ONE,
                    a.openDate(), a.expirationDate(), a.reissueDate(), BigDecimal.ZERO, BigDecimal.ZERO, null);
            assertEquals(NOT_FOUND, svc.update(ghost, cu, ghost, cu).status());
        } finally {
            if (pg != null) pg.stop();
            else if (ds != null) { var c = new JdbcTemplate(ds); c.execute("drop schema public cascade"); c.execute("create schema public"); }
        }
    }

    static void assertInvalid(AccountUpdateService s, Account oa, Customer oc, Account na, Customer nc, String msg) {
        var r = s.update(oa, oc, na, nc);
        assertEquals(INVALID, r.status());
        assertEquals(msg, r.message());
    }
    static Account withStatus(Account a, String st) {
        return new Account(a.acctId(), st, a.currBal(), a.creditLimit(), a.cashCreditLimit(), a.openDate(),
                a.expirationDate(), a.reissueDate(), a.currCycCredit(), a.currCycDebit(), a.groupId());
    }
    static Customer cust(Customer o, String f, String v) {
        String fn = o.firstName(), ln = o.lastName(), ssn = o.ssn(), ph = o.phone1(), zip = o.zip();
        java.time.LocalDate dob = o.dob(); int fico = o.fico();
        switch (f) {
            case "first" -> fn = v; case "last" -> ln = v; case "ssn" -> ssn = v; case "phone" -> ph = v;
            case "zip" -> zip = v; case "fico" -> fico = Integer.parseInt(v); case "dob" -> dob = java.time.LocalDate.parse(v);
        }
        return new Customer(o.custId(), fn, o.middleName(), ln, o.addr1(), o.addr2(), o.addr3(), o.state(), o.country(),
                zip, ph, o.phone2(), ssn, o.govtId(), dob, fico);
    }
}
