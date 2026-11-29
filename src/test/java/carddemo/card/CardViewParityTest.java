package carddemo.card;

import static carddemo.card.CardViewService.Status.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Legacy-parity test for COCRDSLC. DB: env TEST_DB_URL (empty DB) else Testcontainers else skipped. */
class CardViewParityTest {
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
            j.update("insert into account values (10000000001,'Y',0,1,1,null,null,null,0,0,null,null)");
            j.update("insert into account values (10000000002,'Y',0,1,1,null,null,null,0,0,null,null)");
            j.update("insert into card values ('0100000000000001',10000000001,'012','ANN LEE','2030-01-31','Y')");
            var svc = new CardViewService(j);

            assertEquals(NO_INPUT, svc.view(" ", "").status());
            assertEquals(NO_INPUT, svc.view("0", null).status());
            assertEquals(ACCT_REQUIRED, svc.view("", "0100000000000001").status());
            assertEquals(ACCT_INVALID, svc.view("12a", "0100000000000001").status());
            assertEquals(ACCT_INVALID, svc.view("123456789012", "0100000000000001").status());
            assertEquals(CARD_REQUIRED, svc.view("10000000001", "").status());
            assertEquals(CARD_INVALID, svc.view("10000000001", "123").status());
            assertEquals(ACCT_INVALID, svc.view("x", "y").status());           // acct message wins
            assertEquals(NOT_FOUND, svc.view("10000000001", "0100000000000002").status());
            assertEquals(NOT_FOUND, svc.view("10000000002", "0100000000000001").status()); // wrong acct

            var v = svc.view("10000000001", "0100000000000001");
            assertEquals(OK, v.status());
            assertEquals("0100000000000001", v.card().cardNum());               // leading zero kept
            assertEquals("ANN LEE", v.card().embossedName());
            assertEquals(1, v.card().expiryMonth());
            assertEquals(2030, v.card().expiryYear());
            assertEquals("Y", v.card().activeStatus());
        } finally {
            if (pg != null) pg.stop();
            else if (ds != null) { var c = new JdbcTemplate(ds); c.execute("drop schema public cascade"); c.execute("create schema public"); }
        }
    }
}
