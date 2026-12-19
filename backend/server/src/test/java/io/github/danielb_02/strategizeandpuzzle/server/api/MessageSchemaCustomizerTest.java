package io.github.danielb_02.strategizeandpuzzle.server.api;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import org.junit.jupiter.api.Test;

class MessageSchemaCustomizerTest {

    private static final String FIXTURES = "io.github.danielb_02.strategizeandpuzzle.server.api.schemafixture";

    @Test
    void addsEveryRecordAsASchemaWithItsLimits() {
        OpenAPI openApi = new OpenAPI();

        new MessageSchemaCustomizer(FIXTURES).customise(openApi);

        assertThat(openApi.getComponents().getSchemas()).containsOnlyKeys("FixtureRequest");
        Schema<?> request = openApi.getComponents().getSchemas().get("FixtureRequest");
        assertThat(request.getProperties().get("name").getMaxLength()).isEqualTo(20);
        assertThat(request.getProperties().get("count").getMaximum()).isEqualByComparingTo("9");
    }
}
