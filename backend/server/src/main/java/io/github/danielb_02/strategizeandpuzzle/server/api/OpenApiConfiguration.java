package io.github.danielb_02.strategizeandpuzzle.server.api;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The API contract: springdoc's spec plus every {@code message} record as a schema. */
@Configuration(proxyBeanMethods = false)
class OpenApiConfiguration {

    static final String MESSAGE_PACKAGE = "io.github.danielb_02.strategizeandpuzzle.server.message";

    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("Strategize and Puzzle API").version("1"));
    }

    @Bean
    OpenApiCustomizer messageSchemaCustomizer() {
        return new MessageSchemaCustomizer(MESSAGE_PACKAGE);
    }
}
