package carddemo.legacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.math.BigDecimal;
import java.util.Map;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Migrates an empty Postgres and loads the sample files through the real FK constraints.
 * Database: env TEST_DB_URL/TEST_DB_USER/TEST_DB_PASSWORD (must be empty), else Testcontainers, else skipped.
 */
class LegacyLoadTest {
    @Test void loadsSampleDataThroughForeignKeys() throws Exception {
        PostgreSQLContainer<?> pg = null;
        try {
            DataSource ds;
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

            JdbcTemplate jdbc = new JdbcTemplate(ds);
            Map<String, Integer> counts = new LegacyLoader(jdbc).load(LegacyParseTest.DIR);

            counts.forEach((table, n) ->
                    assertEquals(n, jdbc.queryForObject("select count(*) from " + table, Integer.class), table));
            assertEquals(new BigDecimal("194.00"),
                    jdbc.queryForObject("select curr_bal from account where acct_id = 1", BigDecimal.class));
            assertEquals(new BigDecimal("504.77"),
                    jdbc.queryForObject("select amount from daily_tran where tran_id = '0000000000683580'", BigDecimal.class));
        } finally {
            if (pg != null) pg.stop();
        }
    }
}
