package com.querybuilder.app.service;

import com.querybuilder.app.exception.UnsafeSqlException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.ResultSetMetaData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Validates that generated SQL is strictly read-only (SELECT/WITH) and executes it via JdbcTemplate.
 */
@Service
@Slf4j
public class QueryExecutionService {

    public record ExecutionResult(
            boolean executed,
            List<String> columns,
            List<Map<String, Object>> rows,
            int rowCount,
            String error
    ) {
        public static ExecutionResult skipped() {
            return new ExecutionResult(false, List.of(), List.of(), 0, null);
        }
    }

    private static final Pattern SINGLE_QUOTED_LITERALS = Pattern.compile("'([^']|'')*'");
    private static final Pattern SQL_COMMENTS = Pattern.compile("--.*?$|/\\*.*?\\*/", Pattern.MULTILINE | Pattern.DOTALL);
    private static final Pattern FORBIDDEN_KEYWORDS = Pattern.compile(
            "\\b(INSERT|UPDATE|DELETE|DROP|ALTER|TRUNCATE|CREATE|REPLACE|MERGE|GRANT|REVOKE|CALL|EXEC|EXECUTE|INTO\\s+OUTFILE)\\b",
            Pattern.CASE_INSENSITIVE
    );

    private final JdbcTemplate jdbcTemplate;
    private final int maxRows;

    public QueryExecutionService(
            JdbcTemplate jdbcTemplate,
            @Value("${app.sql.max-rows:100}") int maxRows) {
        this.jdbcTemplate = jdbcTemplate;
        this.maxRows = maxRows;
    }

    public ExecutionResult executeReadOnlyQuery(String sql) {
        String normalizedSql = validateAndNormalize(sql);

        try {
            jdbcTemplate.setMaxRows(maxRows);
            List<String> columns = new ArrayList<>();
            List<Map<String, Object>> rows = jdbcTemplate.query(normalizedSql, rs -> {
                ResultSetMetaData meta = rs.getMetaData();
                int count = meta.getColumnCount();
                for (int i = 1; i <= count; i++) {
                    columns.add(meta.getColumnLabel(i));
                }

                List<Map<String, Object>> list = new ArrayList<>();
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= count; i++) {
                        row.put(columns.get(i - 1), rs.getObject(i));
                    }
                    list.add(row);
                }
                return list;
            });

            List<Map<String, Object>> safeRows = rows != null ? rows : List.of();
            return new ExecutionResult(true, columns, safeRows, safeRows.size(), null);
        } catch (DataAccessException ex) {
            String msg = ex.getMostSpecificCause().getMessage();
            log.warn("Generated SQL failed execution: {}", msg);
            return new ExecutionResult(false, List.of(), List.of(), 0, msg);
        }
    }

    String validateAndNormalize(String rawSql) {
        if (rawSql == null || rawSql.isBlank()) {
            throw new UnsafeSqlException("Generated SQL query is empty.");
        }

        String trimmed = rawSql.trim();
        if (trimmed.endsWith(";")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }

        String stripped = SQL_COMMENTS.matcher(trimmed).replaceAll(" ");
        stripped = SINGLE_QUOTED_LITERALS.matcher(stripped).replaceAll("''");

        if (stripped.contains(";")) {
            throw new UnsafeSqlException("Multiple SQL statements are not allowed.");
        }

        String upper = stripped.trim().toUpperCase(Locale.ROOT);
        if (!upper.startsWith("SELECT") && !upper.startsWith("WITH")) {
            throw new UnsafeSqlException("Only read-only SELECT queries are permitted.");
        }

        if (FORBIDDEN_KEYWORDS.matcher(stripped).find()) {
            throw new UnsafeSqlException("Query contains forbidden write or DDL SQL keywords.");
        }

        return trimmed;
    }
}
