package io.github.danielb_02.strategizeandpuzzle.server;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/** Integration test: needs Docker, so only the full gate runs it (Failsafe, profile {@code full}). */
@SpringBootTest
@Import(PostgresContainerConfiguration.class)
class StrategizeAndPuzzleApplicationIT {

    @Test
    void contextLoads() {
        // Fails if the application context cannot start against a real Postgres.
    }
}
