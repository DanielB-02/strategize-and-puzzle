package io.github.danielb_02.strategizeandpuzzle.server.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.danielb_02.strategizeandpuzzle.server.SpringBootTestWithoutDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** Every response carries the security headers (A02, review finding 1.3). */
@SpringBootTestWithoutDatabase
class SecurityHeadersFilterTest {
    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/index.html", "/assets/fixture-Ab12Cd34.js", "/actuator/health/liveness", "/no-such-page"})
    void everyResponseCarriesTheHeaders(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(header().string(
                        "Content-Security-Policy",
                        "default-src 'self'; object-src 'none'; base-uri 'none'; form-action 'self'; frame-ancestors 'none'"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("X-Frame-Options", "DENY"));
    }

    @Test
    void hstsIsSentOnlyOverHttps() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist("Strict-Transport-Security"));
        mockMvc.perform(get("/index.html").secure(true))
                .andExpect(header().string("Strict-Transport-Security", "max-age=31536000"));
    }
}
