package com.querybuilder.app.models;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Structured request payload for natural-language SQL generation and optional execution.
 *
 * @param query   Natural language query text.
 * @param execute Whether to execute the generated SQL query against the connected database (defaults to true).
 */
public record QueryGenerationRequest(
        @NotBlank(message = "Query text must not be blank")
        @Size(max = 1000, message = "Query text must not exceed 1000 characters")
        String query,
        Boolean execute
) {
    public boolean shouldExecute() {
        return execute == null || execute;
    }
}
