package carddemo.card;

import static carddemo.card.CardListService.Status.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Legacy-parity test for COCRDLIC. DB: env TEST_DB_URL (empty DB) else Testcontainers else skipped. */
class CardListParityTest {
    private static List<String> nums(CardListService.Page p) { return p.rows().stream().map(CardListService.Row::cardNum).toList(); }

    @Test void listOutcomes() {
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
            var svc = new CardListService(j);

            assertEquals(NO_RECORDS, svc.list(null, null, null, null).status());   // empty file

            j.update("insert into account values (10000000001,'Y',0,1,1,null,null,null,0,0,null,null)");
            j.update("insert into account values (10000000002,'Y',0,1,1,null,null,null,0,0,null,null)");
            for (int i = 1; i <= 16; i++) {   // 16 cards; every 4th belongs to account 2
                j.update("insert into card values (?,?,'012','N','2030-01-31','Y')",
                        String.format("%016d", i), i % 4 == 0 ? 10000000002L : 10000000001L);
            }

            assertEquals(ACCT_INVALID, svc.list("12a", null, null, null).status());
            assertEquals(ACCT_INVALID, svc.list("123456789012", null, null, null).status());
            assertEquals(CARD_INVALID, svc.list(null, "123", null, null).status());
            assertEquals(ACCT_INVALID, svc.list("x", "y", null, null).status());    // acct message wins
            assertEquals(OK, svc.list("0", "0000000000000000", null, null).status()); // zeros = not supplied

            var p1 = svc.list(null, null, null, null);                              // page 1: 7 rows
            assertEquals(OK, p1.status());
            assertEquals(7, p1.rows().size());
            assertEquals("0000000000000001", p1.rows().get(0).cardNum());           // leading zeros kept
            assertTrue(p1.hasNext());
            assertFalse(p1.hasPrev());

            var p2 = svc.list(null, null, p1.rows().get(6).cardNum(), null);
            assertEquals(7, p2.rows().size());
            assertEquals("0000000000000008", p2.rows().get(0).cardNum());
            assertTrue(p2.hasNext());
            assertTrue(p2.hasPrev());

            var p3 = svc.list(null, null, p2.rows().get(6).cardNum(), null);       // last page: 2 rows
            assertEquals(2, p3.rows().size());
            assertFalse(p3.hasNext());
            assertTrue(p3.hasPrev());

            var back = svc.list(null, null, null, p3.rows().get(0).cardNum());     // PF7 from page 3 = page 2
            assertEquals(nums(p2), nums(back));
            assertTrue(back.hasNext());
            assertTrue(back.hasPrev());
            var back1 = svc.list(null, null, null, back.rows().get(0).cardNum());
            assertEquals(nums(p1), nums(back1));
            assertFalse(back1.hasPrev());

            var byAcct = svc.list("10000000002", null, null, null);                 // filter by account
            assertEquals(4, byAcct.rows().size());
            assertTrue(byAcct.rows().stream().allMatch(r -> r.acctId() == 10000000002L));
            assertFalse(byAcct.hasNext());

            var byCard = svc.list(null, "0000000000000005", null, null);
            assertEquals(List.of("0000000000000005"), nums(byCard));
            assertEquals(NO_RECORDS, svc.list("10000000002", "0000000000000005", null, null).status()); // card of other acct
        } finally {
            if (pg != null) pg.stop();
            else if (ds != null) { var c = new JdbcTemplate(ds); c.execute("drop schema public cascade"); c.execute("create schema public"); }
        }
    }
}
