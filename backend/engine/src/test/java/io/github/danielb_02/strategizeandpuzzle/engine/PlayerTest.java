package io.github.danielb_02.strategizeandpuzzle.engine;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PlayerTest {

    @Test
    void opponentOfRedIsBlue() {
        assertThat(Player.RED.opponent()).isEqualTo(Player.BLUE);
    }

    @Test
    void opponentOfBlueIsRed() {
        assertThat(Player.BLUE.opponent()).isEqualTo(Player.RED);
    }
}
