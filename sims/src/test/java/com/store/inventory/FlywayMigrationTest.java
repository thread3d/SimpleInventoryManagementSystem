package com.store.inventory;

import java.util.Arrays;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties =
        "spring.datasource.url=jdbc:h2:mem:inventory-flyway-test;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class FlywayMigrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    void appliesAllMigrations() {
        MigrationInfo[] migrations = flyway.info().all();

        assertThat(migrations).hasSize(4);
        assertThat(Arrays.stream(migrations).map(info -> info.getVersion().getVersion()))
                .containsExactlyInAnyOrder("1", "2", "3", "4");

        MigrationInfo current = flyway.info().current();
        assertThat(current).isNotNull();
        assertThat(current.getState()).isEqualTo(MigrationState.SUCCESS);
        assertThat(current.getVersion().getVersion()).isEqualTo("4");
    }
}
