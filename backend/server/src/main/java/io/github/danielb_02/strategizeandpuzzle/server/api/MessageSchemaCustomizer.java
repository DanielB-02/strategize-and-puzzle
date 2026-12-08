package io.github.danielb_02.strategizeandpuzzle.server.api;

import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.media.Schema;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.util.ClassUtils;

/**
 * Adds every record in the {@code message} package to the spec as a schema, also the ones no REST endpoint
 * uses (WebSocket messages), so openapi-typescript generates a type for each of them.
 */
final class MessageSchemaCustomizer implements OpenApiCustomizer {

    private final String basePackage;

    MessageSchemaCustomizer(String basePackage) {
        this.basePackage = basePackage;
    }

    @Override
    public void customise(OpenAPI openApi) {
        Components components = Objects.requireNonNullElseGet(openApi.getComponents(), Components::new);
        openApi.setComponents(components);
        ModelConverters converters = ModelConverters.getInstance(true);
        for (Class<?> type : messageRecords()) {
            @SuppressWarnings("rawtypes")
            Map<String, Schema> schemas = converters.readAll(type);
            schemas.forEach(components::addSchemas);
        }
    }

    private List<Class<?>> messageRecords() {
        ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((reader, factory) ->
                Record.class.getName().equals(reader.getClassMetadata().getSuperClassName()));
        ClassLoader classLoader = MessageSchemaCustomizer.class.getClassLoader();
        return scanner.findCandidateComponents(basePackage).stream()
                .map(BeanDefinition::getBeanClassName)
                .filter(Objects::nonNull)
                .sorted(Comparator.naturalOrder())
                .<Class<?>>map(name -> ClassUtils.resolveClassName(name, classLoader))
                .toList();
    }
}
