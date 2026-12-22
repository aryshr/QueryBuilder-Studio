package com.querybuilder.app.service;

import com.querybuilder.app.exception.UnsafeSqlException;
import com.querybuilder.app.models.QueryGenerationResponse;
import com.querybuilder.app.service.helper.QueryServiceHelper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.regex.Pattern;

/**
 * Orchestrates natural-language SQL generation and safe read-only execution
 * against the live database.
 */
@Service
@RequiredArgsConstructor
public class QueryService {

    private static final Pattern DESTRUCTIVE_INTENT = Pattern.compile(
            "^\\s*(delete|drop|truncate|insert|update|alter|create|grant|revoke)\\b"
                    + "|\\b(delete|drop|truncate)\\s+(all|from|table|the)\\b",
            Pattern.CASE_INSENSITIVE);

    private final QueryServiceHelper helper;
    private final QueryExecutionService executionService;

    public QueryGenerationResponse generateSql(String userQuery, boolean execute) {
        if (userQuery == null || userQuery.isBlank()) {
            throw new IllegalArgumentException("Natural language query must not be empty.");
        }

        String trimmedQuery = userQuery.trim();
        if (DESTRUCTIVE_INTENT.matcher(trimmedQuery).find()) {
            throw new UnsafeSqlException(
                    "Destructive or write requests (DELETE, DROP, UPDATE, INSERT, ALTER) are blocked. Only read-only queries are permitted.");
        }

        var outcome = helper.generateWithFallback(trimmedQuery);
        String cleanSql = outcome.sqlQuery().trim();

        var execution = execute
                ? executionService.executeReadOnlyQuery(cleanSql)
                : QueryExecutionService.ExecutionResult.skipped();

        return new QueryGenerationResponse(
                cleanSql,
                outcome.identifiedTables(),
                outcome.explanation(),
                outcome.generationMode(),
                execution.executed(),
                execution.columns(),
                execution.rows(),
                execution.rowCount(),
                execution.error());
    }
}
