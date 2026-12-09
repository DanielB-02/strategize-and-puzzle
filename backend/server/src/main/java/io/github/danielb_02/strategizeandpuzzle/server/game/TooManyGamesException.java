package io.github.danielb_02.strategizeandpuzzle.server.game;

/** The server holds the maximum number of games and refuses a new one (N-03.1). */
public class TooManyGamesException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public TooManyGamesException(int maximum) {
        super("The server already holds " + maximum + " games. Try again later.");
    }
}
