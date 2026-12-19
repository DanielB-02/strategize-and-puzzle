package io.github.danielb_02.strategizeandpuzzle.server.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.danielb_02.strategizeandpuzzle.server.message.out.GameCreated;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class GameServiceTest {

    private final FakeGameStore store = new FakeGameStore();
    private final GameService service =
            new GameService(store, Clock.fixed(Instant.parse("2026-12-09T12:00:00Z"), ZoneOffset.UTC));

    @Test
    void removesGamesWithoutMoveForSevenDaysBeforeCreatingOne() {
        service.create();

        assertThat(store.calls).containsExactly("delete", "count", "insert");
        assertThat(store.cutoff).isEqualTo(Instant.parse("2026-12-02T12:00:00Z"));
    }

    @Test
    void N_03_1_refusesANewGameWhenAHundredExist() {
        store.games = 100;

        assertThatThrownBy(service::create).isInstanceOf(TooManyGamesException.class).hasMessageContaining("100 games");

        // Stale games are removed before counting, so abandoned games never block a new one.
        assertThat(store.calls).containsExactly("delete", "count");
    }

    @Test
    void N_03_1_stillCreatesTheHundredthGame() {
        store.games = 99;

        assertThat(service.create().gameId()).isEqualTo(FakeGameStore.ID);
    }

    @Test
    void storesOnlyTheHashesOfTwoLongDifferentTokens() {
        GameCreated created = service.create();

        assertThat(created.gameId()).isEqualTo(FakeGameStore.ID);
        assertThat(created.seatToken()).matches("[A-Za-z0-9_-]{43}").isNotEqualTo(created.joinToken());
        assertThat(created.joinToken()).matches("[A-Za-z0-9_-]{43}");
        assertThat(store.redTokenHash).isEqualTo(Tokens.hash(created.seatToken())).hasSize(32);
        assertThat(store.joinTokenHash).isEqualTo(Tokens.hash(created.joinToken())).hasSize(32);
    }

    @Test
    void sendsTheLakesSoTheFrontendNeedsNoRules() {
        assertThat(service.create().lakes()).hasSize(8).contains("C5", "H6");
    }
}
