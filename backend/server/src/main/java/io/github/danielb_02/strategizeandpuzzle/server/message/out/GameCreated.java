package io.github.danielb_02.strategizeandpuzzle.server.message.out;

import java.util.List;
import java.util.UUID;

/**
 * Answer to creating a game (walking skeleton).
 *
 * @param gameId the game
 * @param seatToken player 1's secret seat token; the browser keeps it, the server stores only its hash
 * @param joinToken the single-use token for the invite link
 * @param lakes the lake squares, so the frontend draws the board without knowing the rules (I-01)
 */
public record GameCreated(UUID gameId, String seatToken, String joinToken, List<String> lakes) {
    public GameCreated {
        lakes = List.copyOf(lakes);
    }
}
