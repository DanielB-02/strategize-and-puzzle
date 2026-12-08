package io.github.danielb_02.strategizeandpuzzle.server;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Cache headers for the frontend that the server serves (docs/project-plan.md, Free hosting: Static files). */
@SpringBootTestWithoutDatabase
class StaticResourcesTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void hashedAssetsAreCachedForAYear() throws Exception {
        // Fixture in src/test/resources/static/assets, named like a Vite build output.
        mockMvc.perform(get("/assets/fixture-Ab12Cd34.js"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"));
    }

    @Test
    void indexHtmlIsRevalidatedOnEveryLoad() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-cache"));
    }
}
