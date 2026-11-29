package carddemo.account;

import static carddemo.account.AccountViewService.Status.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.math.BigDecimal;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Legacy-parity test for COACTVWC. DB: env TEST_DB_URL (empty DB) else Testcontainers else skipped. */
class AccountViewParityTest {
    @Test void viewOutcomes() {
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
            j.update("insert into customer (cust_id, first_name, last_name, ssn, fico_credit_score) values (1,'Ann','Lee','012345678',750)");
            j.update("insert into account values (10000000001,'Y',-123.45,5000.00,1000.00,'2020-01-31','2030-01-31','2025-01-31',10.10,20.20,null,'A000000000')");
            j.update("insert into account values (10000000002,'Y',0,1,1,null,null,null,0,0,null,null)");   // no xref
            j.update("insert into account values (10000000003,'Y',0,1,1,null,null,null,0,0,null,null)");
            j.update("insert into card values ('4111111111111111',10000000001,'123','ANN LEE','2030-01-31','Y')");
            j.update("insert into card_xref values ('4111111111111111',1,10000000001)");
            var svc = new AccountViewService(j);

            assertEquals(ID_REQUIRED, svc.view("  ").status());
            assertEquals(ID_INVALID, svc.view("abc").status());
            assertEquals(ID_INVALID, svc.view("00000000000").status());
            assertEquals(ID_INVALID, svc.view("123456789012").status());      // 12 digits
            assertEquals(XREF_NOT_FOUND, svc.view("99999999999").status());
            assertEquals(XREF_NOT_FOUND, svc.view("10000000002").status());

            var v = svc.view("10000000001");
            assertEquals(OK, v.status());
            assertEquals(new BigDecimal("-123.45"), v.account().currBal());   // sign + scale preserved
            assertEquals("012345678", v.customer().ssn());                    // leading zero kept
            assertEquals(750, v.customer().fico());

            // VSAM has no FKs, so orphans happen: drop FKs to reproduce them
            j.execute("alter table card_xref drop constraint card_xref_acct_id_fkey");
            j.execute("alter table card_xref drop constraint card_xref_cust_id_fkey");
            j.execute("alter table card_xref drop constraint card_xref_card_num_fkey");
            j.update("insert into card_xref values ('4111111111111112',1,10000000009)");   // acct missing
            assertEquals(ACCT_NOT_FOUND, svc.view("10000000009").status());
            j.update("insert into card_xref values ('4111111111111113',777,10000000003)"); // customer missing
            assertEquals(CUST_NOT_FOUND, svc.view("10000000003").status());
        } finally {
            if (pg != null) pg.stop();
            else if (ds != null) { var c = new JdbcTemplate(ds); c.execute("drop schema public cascade"); c.execute("create schema public"); }  // leave shared DB empty
        }
    }
}
