package io.github.danielb_02.strategizeandpuzzle.engine;

/** The two sides of a game. */
public enum Player {
    RED,
    BLUE;

    /** Returns the other player. */
    public Player opponent() {
        return this == RED ? BLUE : RED;
    }
}
