package io.github.danielb_02.strategizeandpuzzle.server.game;

import io.github.danielb_02.strategizeandpuzzle.engine.Board;
import io.github.danielb_02.strategizeandpuzzle.server.message.out.GameCreated;
import io.github.danielb_02.strategizeandpuzzle.server.store.GameStore;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Creates games. The only place that hands out tokens. */
@Service
public class GameService {

    /** Games without a move for this long are removed when a new game is created (P-10.1). */
    static final Duration STALE_AFTER = Duration.ofDays(7);

    /**
     * At most this many games exist at once (N-03.1). The skeleton is public from the first deploy, so the limit is
     * here from the start (review finding 1.5). Two requests at the same moment can both pass the count; the limit
     * protects the storage, it isn't an exact number.
     */
    static final int MAXIMUM_GAMES = 100;

    private final GameStore store;
    private final Clock clock;

    public GameService(GameStore store, Clock clock) {
        this.store = store;
        this.clock = clock;
    }

    /**
     * Removes stale games first, then creates a game for player 1 (Red) with a single-use join token.
     *
     * @throws TooManyGamesException when the maximum number of games exists
     */
    @Transactional
    public GameCreated create() {
        store.deleteGamesWithoutMoveSince(clock.instant().minus(STALE_AFTER));
        if (store.countGames() >= MAXIMUM_GAMES) {
            throw new TooManyGamesException(MAXIMUM_GAMES);
        }
        String seatToken = Tokens.newToken();
        String joinToken = Tokens.newToken();
        UUID id = store.insertGame(Tokens.hash(seatToken), Tokens.hash(joinToken));
        return new GameCreated(id, seatToken, joinToken, Board.LAKES);
    }
}
