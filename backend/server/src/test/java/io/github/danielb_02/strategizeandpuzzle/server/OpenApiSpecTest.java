package io.github.danielb_02.strategizeandpuzzle.server;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Writes the API contract to the committed file the frontend generates its types from. It only writes, never
 * reads: the gate and CI fail when the file differs from the committed one after the tests ({@code git diff}).
 */
@SpringBootTestWithoutDatabase
@TestPropertySource(properties = "springdoc.api-docs.enabled=true")
class OpenApiSpecTest {

    /** Relative to backend/server, the working directory of the tests. */
    static final Path SPEC = Path.of("../../frontend/src/shared/api/openapi.json");

    @Autowired
    private MockMvc mockMvc;

    @Test
    void writesTheSpec() throws Exception {
        String spec = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(UTF_8);
        assertThat(spec).contains("\"openapi\" : \"3.1");

        Files.createDirectories(SPEC.getParent());
        Files.writeString(SPEC, spec.strip() + "\n", UTF_8);
    }
}
