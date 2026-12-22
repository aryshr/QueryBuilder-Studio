package com.querybuilder.app.service.helper;

import com.querybuilder.app.service.QueryExecutionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class OfflineSqlFallbackServiceTest {

    @Autowired
    private OfflineSqlFallbackService fallbackService;

    @Autowired
    private QueryExecutionService executionService;

    @ParameterizedTest
    @ValueSource(strings = {
            "Get all active users who made purchases in the last 30 days",
            "Show total spent per customer",
            "List top selling products by quantity",
            "Show all pending orders",
            "Find products with low stock",
            "List electronics products",
            "Show detailed order line items",
            "How many users are in each status?"
    })
    void fallbackQueriesAreValidAndExecuteCleanlyAgainstLiveDatabase(String prompt) {
        List<String> tables = fallbackService.identifyRelevantTables(prompt);
        String sql = fallbackService.generateSql(prompt, tables);

        assertThat(tables).isNotEmpty();
        assertThat(sql).isNotBlank();

        var result = executionService.executeReadOnlyQuery(sql);
        assertThat(result.executed())
                .as("SQL failed for prompt '%s': %s\nSQL:\n%s", prompt, result.error(), sql)
                .isTrue();
    }

    @Test
    void identifiesMultipleTablesForJoinRequests() {
        List<String> tables = fallbackService.identifyRelevantTables("Show active users and their orders");
        assertThat(tables).contains("users", "orders");
    }
}
