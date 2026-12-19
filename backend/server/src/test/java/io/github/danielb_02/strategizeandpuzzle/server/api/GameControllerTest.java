package io.github.danielb_02.strategizeandpuzzle.server.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.danielb_02.strategizeandpuzzle.server.game.FakeGameStore;
import io.github.danielb_02.strategizeandpuzzle.server.game.GameService;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/** The controller alone, with a fake store: no Spring context, no database. */
class GameControllerTest {

    private final FakeGameStore store = new FakeGameStore();
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(
                    new GameController(new GameService(store, Clock.systemUTC())))
            .build();

    @Test
    void createsAGameAndForbidsCachingTheTokens() throws Exception {
        mockMvc.perform(post("/api/games"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.gameId").value(FakeGameStore.ID.toString()))
                .andExpect(jsonPath("$.seatToken").isString())
                .andExpect(jsonPath("$.joinToken").isString())
                .andExpect(jsonPath("$.lakes.length()").value(8));
    }

    @Test
    void N_03_1_answers503WithTheReasonWhenTheServerIsFull() throws Exception {
        store.games = 100;

        mockMvc.perform(post("/api/games"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("The server already holds 100 games. Try again later."));
    }
}
