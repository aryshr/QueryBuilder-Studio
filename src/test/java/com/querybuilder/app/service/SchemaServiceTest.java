package com.querybuilder.app.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querybuilder.app.models.sql.TableSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SchemaServiceTest {

    private SchemaService schemaService;

    @BeforeEach
    void setUp() throws IOException {
        schemaService = new SchemaService(new ObjectMapper());
    }

    @Test
    void loadsAllFourTablesFromJsonFallback() {
        List<TableSchema> schemas = schemaService.getAllSchemas();
        assertThat(schemas)
                .extracting(TableSchema::name)
                .containsExactlyInAnyOrder("users", "orders", "products", "order_items");
    }

    @Test
    void findRelevantTablesMatchesCaseInsensitivelyAndIgnoresUnknown() {
        List<TableSchema> found = schemaService.findRelevantTables(List.of("USERS", "orders", "nonexistent"));
        assertThat(found)
                .extracting(TableSchema::name)
                .containsExactlyInAnyOrder("users", "orders");
    }

    @Test
    void generateSchemaContextIncludesColumnsPrimaryKeyAndForeignKeys() {
        List<TableSchema> orders = schemaService.findRelevantTables(List.of("orders"));
        String context = schemaService.generateSchemaContext(orders);

        assertThat(context)
                .contains("Table: orders")
                .contains("user_id")
                .contains("Primary Key: id")
                .contains("user_id -> users(id)");
    }
}
