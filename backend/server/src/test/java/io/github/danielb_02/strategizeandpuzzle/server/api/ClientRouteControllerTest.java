package io.github.danielb_02.strategizeandpuzzle.server.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.danielb_02.strategizeandpuzzle.server.SpringBootTestWithoutDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** The invite link opens the frontend instead of a 404 (review finding 1.2). */
@SpringBootTestWithoutDatabase
class ClientRouteControllerTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void theInviteLinkIsAnsweredWithTheFrontend() throws Exception {
        mockMvc.perform(get("/join/0b0e6c5e-1111-2222-3333-444455556666"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void anUnknownPathIsStillNotFound() throws Exception {
        mockMvc.perform(get("/no-such-page")).andExpect(status().isNotFound());
    }
}
