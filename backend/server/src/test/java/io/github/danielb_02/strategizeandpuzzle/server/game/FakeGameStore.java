package io.github.danielb_02.strategizeandpuzzle.server.game;

import io.github.danielb_02.strategizeandpuzzle.server.store.GameStore;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Records what game asks of the store, without a database. */
public class FakeGameStore extends GameStore {

    public static final UUID ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    public final List<String> calls = new ArrayList<>();
    public Instant cutoff;
    public byte[] redTokenHash;
    public byte[] joinTokenHash;
    public int games;

    public FakeGameStore() {
        super(null);
    }

    @Override
    public int deleteGamesWithoutMoveSince(Instant cutoff) {
        calls.add("delete");
        this.cutoff = cutoff;
        return 0;
    }

    @Override
    public int countGames() {
        calls.add("count");
        return games;
    }

    @Override
    public UUID insertGame(byte[] redTokenHash, byte[] joinTokenHash) {
        calls.add("insert");
        this.redTokenHash = redTokenHash;
        this.joinTokenHash = joinTokenHash;
        return ID;
    }
}
