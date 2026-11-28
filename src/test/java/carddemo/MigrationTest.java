package carddemo;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.sql.ResultSet;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Applies all Flyway migrations to a real Postgres. Skipped when Docker is unavailable. */
@Testcontainers(disabledWithoutDocker = true)
class MigrationTest {
    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @Test
    void migrationsApplyAndCreateCoreTables() throws Exception {
        Flyway.configure()
                .dataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword())
                .load()
                .migrate();
        try (Connection c = pg.createConnection("");
             ResultSet rs = c.createStatement().executeQuery(
                     "select count(*) from information_schema.tables where table_schema='public' "
                             + "and table_name in ('account','card','card_xref','customer','sec_user','transaction')")) {
            rs.next();
            assertEquals(6, rs.getInt(1));
        }
    }
}
