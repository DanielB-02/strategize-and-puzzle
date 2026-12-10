package io.github.danielb_02.strategizeandpuzzle.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BoardTest {

    @Test
    void hasTwoLakesOfFourSquaresInTheMiddleRows() {
        assertThat(Board.LAKES).containsExactlyInAnyOrder("C5", "D5", "C6", "D6", "G5", "H5", "G6", "H6");
    }
}
