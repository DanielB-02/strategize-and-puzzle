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

    /**
     * The jar's files all carry the same fixed date, so a Last-Modified header says nothing. With it, a browser
     * that revalidates index.html after a deploy gets "304 Not Modified" and keeps the old page, which points at
     * asset files the new release no longer has.
     */
    @Test
    void indexHtmlIsSentAgainWhenABrowserRevalidatesIt() throws Exception {
        mockMvc.perform(get("/index.html").header("If-Modified-Since", "Wed, 09 Dec 2026 12:00:00 GMT"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Last-Modified"));
    }
}
