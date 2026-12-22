package com.querybuilder.app.service.helper;

import com.querybuilder.app.service.SchemaService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Coordinates AI prompt execution via Spring AI ChatClient and gracefully falls
 * back
 * to OfflineSqlFallbackService when OpenAI is unconfigured or unavailable.
 */
@Component
@Slf4j
public class QueryServiceHelper {

    public record SqlGenerationOutcome(
            List<String> identifiedTables,
            String sqlQuery,
            String generationMode,
            String explanation) {
    }

    private final SchemaService schemaService;
    private final OfflineSqlFallbackService fallbackService;
    private final ChatClient chatClient;
    private final String apiKey;
    private final String aiMode;
    private final boolean fallbackEnabled;
    private final String sqlDialect;

    private static final String TABLE_IDENTIFICATION_PROMPT = """
            Given the following database tables and user query, identify which tables are needed.

            Available Tables:
            {availableTables}

            User Query: {userQuery}

            Respond with ONLY the table names separated by commas, nothing else.
            Example: users,orders
            """;

    private static final String SQL_GENERATION_PROMPT = """
            You are an expert SQL query generator. Generate a read-only SELECT SQL query based on the user's request.

            {schemaContext}

            User Query: {userQuery}

            Requirements:
            - Target SQL dialect: {sqlDialect}
            - Generate ONLY a valid read-only SELECT query (no INSERT, UPDATE, DELETE, DROP, or DDL)
            - Use proper JOIN syntax when multiple tables are involved
            - Include appropriate WHERE clauses for filtering
            - Use meaningful aliases for readability
            - Do not include markdown formatting or explanations

            Generate the SQL query:
            """;

    @Autowired
    public QueryServiceHelper(
            SchemaService schemaService,
            OfflineSqlFallbackService fallbackService,
            ObjectProvider<ChatModel> chatModelProvider,
            @Value("${spring.ai.openai.api-key:}") String apiKey,
            @Value("${app.ai.mode:auto}") String aiMode,
            @Value("${app.ai.fallback-enabled:true}") boolean fallbackEnabled,
            @Value("${app.sql.dialect:H2 (ANSI SQL)}") String sqlDialect) {
        this.schemaService = schemaService;
        this.fallbackService = fallbackService;
        ChatModel chatModel = chatModelProvider != null ? chatModelProvider.getIfAvailable() : null;
        this.chatClient = chatModel != null ? ChatClient.builder(chatModel).build() : null;
        this.apiKey = apiKey;
        this.aiMode = aiMode;
        this.fallbackEnabled = fallbackEnabled;
        this.sqlDialect = sqlDialect;
    }

    public boolean isLiveAiConfigured() {
        return !"offline".equalsIgnoreCase(aiMode)
                && chatClient != null
                && apiKey != null
                && !apiKey.isBlank()
                && !"demo-key".equalsIgnoreCase(apiKey.trim())
                && !"your-api-key".equalsIgnoreCase(apiKey.trim());
    }

    /**
     * Runs the two-stage generation pipeline (table identification + SQL
     * generation) using OpenAI when
     * configured and reachable, or falls back to the deterministic offline engine.
     */
    public SqlGenerationOutcome generateWithFallback(String userQuery) {
        if ("offline".equalsIgnoreCase(aiMode)) {
            return runOfflineFallback(userQuery,
                    "Generated using offline rule-based SQL fallback (app.ai.mode=offline)");
        }

        if (!isLiveAiConfigured()) {
            if (!fallbackEnabled) {
                throw new IllegalStateException("API key is not configured and offline fallback is disabled.");
            }
            log.info("API key not configured; using offline fallback SQL generator.");
            return runOfflineFallback(userQuery, "Generated using offline fallback (OPENAI_API_KEY not configured)");
        }

        try {
            List<String> tables = identifyRelevantTables(userQuery);
            var relevantSchemas = schemaService.findRelevantTables(tables);
            if (relevantSchemas.isEmpty()) {
                relevantSchemas = schemaService.getAllSchemas();
            }
            String schemaContext = schemaService.generateSchemaContext(relevantSchemas);
            String sql = generateSqlQuery(userQuery, schemaContext);
            return new SqlGenerationOutcome(tables, sql, "OPENAI", "SQL query generated successfully via OpenAI");
        } catch (RuntimeException ex) {
            if (!fallbackEnabled) {
                throw ex;
            }
            log.warn("OpenAI call failed ({}); falling back to offline SQL generator.", ex.getMessage());
            return runOfflineFallback(userQuery, "OpenAI unavailable; generated using offline fallback");
        }
    }

    public List<String> identifyRelevantTables(String userQuery) {
        var allSchemas = schemaService.getAllSchemas();
        var tableList = allSchemas.stream()
                .map(schema -> String.format("- %s: %s", schema.name(), schema.description()))
                .collect(Collectors.joining("\n"));

        var prompt = new PromptTemplate(TABLE_IDENTIFICATION_PROMPT)
                .create(Map.of(
                        "availableTables", tableList,
                        "userQuery", userQuery));

        var response = chatClient.prompt(prompt).call().content();
        if (response == null || response.isBlank()) {
            return List.of();
        }

        return Pattern.compile(",\\s*")
                .splitAsStream(response.trim())
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());
    }

    public String generateSqlQuery(String userQuery, String schemaContext) {
        var prompt = new PromptTemplate(SQL_GENERATION_PROMPT)
                .create(Map.of(
                        "schemaContext", schemaContext,
                        "userQuery", userQuery,
                        "sqlDialect", sqlDialect));

        var response = chatClient.prompt(prompt).call().content();
        return extractSqlFromResponse(response);
    }

    String extractSqlFromResponse(String response) {
        if (response == null) {
            return "";
        }
        var sqlPattern = Pattern.compile("```(?:sql)?\\s*(.+?)```", Pattern.DOTALL | Pattern.CASE_INSENSITIVE);
        var matcher = sqlPattern.matcher(response);

        if (matcher.find()) {
            return matcher.group(1).trim();
        }

        return response.trim();
    }

    private SqlGenerationOutcome runOfflineFallback(String userQuery, String explanation) {
        List<String> tables = fallbackService.identifyRelevantTables(userQuery);
        String sql = fallbackService.generateSql(userQuery, tables);
        return new SqlGenerationOutcome(tables, sql, "OFFLINE_FALLBACK", explanation);
    }
}
