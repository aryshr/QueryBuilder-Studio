package com.querybuilder.app.models;

import java.util.List;
import java.util.Map;

/**
 * Represents the response from query generation and live database execution.
 *
 * @param sqlQuery         The generated SQL query.
 * @param identifiedTables Table names identified as relevant to the request.
 * @param explanation      Status or summary of how the query was generated.
 * @param generationMode   Indicates whether OpenAI or the offline fallback generated the SQL.
 * @param executed         Whether the SQL query executed successfully on the live database.
 * @param columns          Column names in the query result set.
 * @param rows             Result rows returned from the database.
 * @param rowCount         Number of rows returned.
 * @param executionError   Error message if SQL execution failed.
 */
public record QueryGenerationResponse(
        String sqlQuery,
        List<String> identifiedTables,
        String explanation,
        String generationMode,
        boolean executed,
        List<String> columns,
        List<Map<String, Object>> rows,
        int rowCount,
        String executionError
) {}
