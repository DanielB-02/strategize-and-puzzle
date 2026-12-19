package io.github.danielb_02.strategizeandpuzzle.server.store;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.danielb_02.strategizeandpuzzle.server.PostgresContainerConfiguration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** Integration test on Postgres (CI): token hashes are stored, stale games are removed (P-10.1). */
@SpringBootTest
@Import(PostgresContainerConfiguration.class)
class GameStoreIT {

    @Autowired
    private GameStore store;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void insertsAGameWithTheHashes() {
        byte[] red = hash(1);
        byte[] join = hash(2);

        UUID id = store.insertGame(red, join);

        assertThat(jdbc.queryForObject("SELECT red_token_hash FROM game WHERE id = ?", byte[].class, id)).isEqualTo(red);
        assertThat(jdbc.queryForObject("SELECT join_token_hash FROM game WHERE id = ?", byte[].class, id)).isEqualTo(join);
    }

    @Test
    void removesOnlyGamesWithoutARecentMove() {
        UUID stale = store.insertGame(hash(3), hash(4));
        UUID recentMove = store.insertGame(hash(5), hash(6));
        UUID fresh = store.insertGame(hash(7), hash(8));
        jdbc.update("UPDATE game SET created_at = now() - interval '8 days' WHERE id IN (?, ?)", stale, recentMove);
        jdbc.update("INSERT INTO move (game_id, move_number, from_square, to_square) VALUES (?, 1, 'A4', 'A5')", recentMove);

        store.deleteGamesWithoutMoveSince(Instant.now().minusSeconds(7 * 24 * 3600));

        assertThat(jdbc.queryForList("SELECT id FROM game", UUID.class)).contains(recentMove, fresh).doesNotContain(stale);
    }

    private static byte[] hash(int seed) {
        byte[] bytes = new byte[32];
        bytes[0] = (byte) seed;
        return bytes;
    }
}
