package io.github.danielb_02.strategizeandpuzzle.engine;

import java.util.List;

/** The board (docs/rules.md): 10 by 10 squares, columns A to J, rows 1 to 10, with two lakes of four squares. */
public final class Board {

    /** Squares no piece may enter: C5, D5, C6, D6 and G5, H5, G6, H6. */
    public static final List<String> LAKES = List.of("C5", "D5", "C6", "D6", "G5", "H5", "G6", "H6");

    private Board() {}
}
