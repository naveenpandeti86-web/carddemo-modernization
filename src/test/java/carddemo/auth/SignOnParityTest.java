package carddemo.auth;

import static carddemo.auth.SignOnService.Outcome.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.PostgreSQLContainer;

/** Legacy-parity test for COSGN00C. DB: env TEST_DB_URL (empty DB) else Testcontainers else skipped. */
class SignOnParityTest {
    @Test void signOnOutcomes() {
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
            var enc = new BCryptPasswordEncoder();
            jdbc.update("insert into sec_user values ('ADMIN001','Ada','Min',?,'A')", enc.encode("PASSWORD"));
            jdbc.update("insert into sec_user values ('USER0001','Una','User','PASSWORD','U')"); // legacy plaintext
            var svc = new SignOnService(jdbc, enc);

            assertEquals(ID_REQUIRED, svc.signOn("  ", "x"));
            assertEquals(PWD_REQUIRED, svc.signOn("admin001", ""));
            assertEquals(NOT_FOUND, svc.signOn("NOBODY", "x"));
            assertEquals(WRONG_PWD, svc.signOn("ADMIN001", "nope"));
            assertEquals(OK_ADMIN, svc.signOn("admin001 ", "password"));   // uppercased + trimmed
            assertEquals(OK_USER, svc.signOn("USER0001", "PASSWORD"));     // plaintext accepted, rehashed
            assertTrue(jdbc.queryForObject("select pwd from sec_user where usr_id='USER0001'", String.class).startsWith("$2"));
            assertEquals(OK_USER, svc.signOn("USER0001", "password"));     // now via hash
            assertEquals("Wrong Password. Try again ...", WRONG_PWD.message);

            // X(08) truncation: chars beyond 8 are ignored, as in the COBOL MOVE
            assertEquals(OK_ADMIN, svc.signOn("ADMIN001XYZ", "PASSWORDEXTRA"));
            assertEquals(WRONG_PWD, svc.signOn("ADMIN001", "PASSWORX"));

            // RESP other than 0/13: break the table, expect the legacy message
            jdbc.execute("alter table sec_user rename to sec_user_x");
            assertEquals(UNABLE_TO_VERIFY, svc.signOn("ADMIN001", "PASSWORD"));
            assertEquals("Unable to verify the User ...", UNABLE_TO_VERIFY.message);
            jdbc.execute("alter table sec_user_x rename to sec_user");
        } finally {
            if (pg != null) pg.stop();
        }
    }
}
