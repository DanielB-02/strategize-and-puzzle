package io.github.danielb_02.strategizeandpuzzle.server;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/** Integration test: Flyway applies V1 on Postgres, and the schema refuses what it must refuse. */
@SpringBootTest
@Import(PostgresContainerConfiguration.class)
class FirstMigrationIT {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void aSecondMoveWithTheSameNumberIsRefused() {
        UUID game = newGame();
        jdbc.update("INSERT INTO move (game_id, move_number, from_square, to_square) VALUES (?, 1, 'A4', 'A5')", game);

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO move (game_id, move_number, from_square, to_square) VALUES (?, 1, 'B4', 'B5')",
                        game))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void aSquareOutsideTheBoardIsRefused() {
        UUID game = newGame();

        assertThatThrownBy(() -> jdbc.update(
                        "INSERT INTO move (game_id, move_number, from_square, to_square) VALUES (?, 1, 'K1', 'J1')",
                        game))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void deletingAGameDeletesItsSetupAndMoves() {
        UUID game = newGame();
        jdbc.update("INSERT INTO setup_piece (game_id, colour, square, piece) VALUES (?, 'RED', 'A1', 'F')", game);
        jdbc.update("INSERT INTO move (game_id, move_number, from_square, to_square) VALUES (?, 1, 'A4', 'A5')", game);

        jdbc.update("DELETE FROM game WHERE id = ?", game);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM setup_piece WHERE game_id = ?", Long.class, game))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM move WHERE game_id = ?", Long.class, game))
                .isZero();
    }

    private UUID newGame() {
        // Each test gets its own red token hash, because the column is unique.
        UUID id = UUID.randomUUID();
        jdbc.update(
                "INSERT INTO game (id, red_token_hash) VALUES (?, sha256(?::text::bytea))", id, id.toString());
        return id;
    }
}
