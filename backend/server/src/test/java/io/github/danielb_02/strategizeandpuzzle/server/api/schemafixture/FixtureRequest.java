package io.github.danielb_02.strategizeandpuzzle.server.api.schemafixture;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Size;

/** A message-like record for MessageSchemaCustomizerTest. */
public record FixtureRequest(@Size(max = 20) String name, @Max(9) int count) {}
