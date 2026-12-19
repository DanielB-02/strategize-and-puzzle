package io.github.danielb_02.strategizeandpuzzle.server.store;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Games in Postgres. Stores token hashes only, never tokens. */
@Repository
public class GameStore {

    private final JdbcClient jdbc;

    public GameStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Removes every game created before {@code cutoff} without a move since then (P-10.1). Returns how many. */
    public int deleteGamesWithoutMoveSince(Instant cutoff) {
        OffsetDateTime at = cutoff.atOffset(ZoneOffset.UTC);
        return jdbc.sql("""
                        DELETE FROM game g
                        WHERE g.created_at < :cutoff
                          AND NOT EXISTS (SELECT 1 FROM move m WHERE m.game_id = g.id AND m.created_at >= :cutoff)
                        """)
                .param("cutoff", at)
                .update();
    }

    /** The number of games. */
    public int countGames() {
        return jdbc.sql("SELECT count(*) FROM game").query(Integer.class).single();
    }

    /** Inserts a new game with player 1's seat token hash and the join token hash. Returns its id. */
    public UUID insertGame(byte[] redTokenHash, byte[] joinTokenHash) {
        return jdbc.sql("INSERT INTO game (red_token_hash, join_token_hash) VALUES (:red, :join) RETURNING id")
                .param("red", redTokenHash)
                .param("join", joinTokenHash)
                .query(UUID.class)
                .single();
    }
}
