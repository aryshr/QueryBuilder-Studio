package com.querybuilder.app.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.querybuilder.app.models.sql.ColumnSchema;
import com.querybuilder.app.models.sql.ForeignKey;
import com.querybuilder.app.models.sql.TableSchema;
import com.querybuilder.app.models.sql.TableSchemaConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Loads database schema from the live JDBC connection (enriched with
 * descriptions from
 * table-schemas.json) and formats schema context for AI prompts.
 */
@Service
@Slf4j
public class SchemaService {

    private final TableSchemaConfig fallbackConfig;
    private final DataSource dataSource;

    public SchemaService(ObjectMapper objectMapper) throws IOException {
        this(objectMapper, null);
    }

    @Autowired
    public SchemaService(ObjectMapper objectMapper, ObjectProvider<DataSource> dataSourceProvider) throws IOException {
        var resource = new ClassPathResource("table-schemas.json");
        this.fallbackConfig = objectMapper.readValue(resource.getInputStream(), TableSchemaConfig.class);
        this.dataSource = dataSourceProvider != null ? dataSourceProvider.getIfAvailable() : null;
    }

    public List<TableSchema> getAllSchemas() {
        if (dataSource != null) {
            try {
                List<TableSchema> liveSchemas = introspectLiveSchema();
                if (!liveSchemas.isEmpty()) {
                    return liveSchemas;
                }
            } catch (SQLException ex) {
                log.warn("Live schema lookup failed, using table-schemas.json: {}", ex.getMessage());
            }
        }
        return fallbackConfig.tables();
    }

    public List<TableSchema> findRelevantTables(List<String> tableNames) {
        if (tableNames == null || tableNames.isEmpty()) {
            return List.of();
        }
        Set<String> wanted = tableNames.stream()
                .map(n -> n.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());

        return getAllSchemas().stream()
                .filter(t -> wanted.contains(t.name().toLowerCase(Locale.ROOT)))
                .toList();
    }

    public String generateSchemaContext(List<TableSchema> tables) {
        var sb = new StringBuilder("Database Schema Information:\n\n");
        for (var table : tables) {
            sb.append("Table: ").append(table.name()).append('\n');
            sb.append("Description: ").append(table.description()).append('\n');
            sb.append("Columns:\n");
            for (var col : table.columns()) {
                sb.append("  - ").append(col.name()).append(" (").append(col.type()).append("): ")
                        .append(col.description()).append('\n');
            }
            sb.append("Primary Key: ").append(table.primaryKey()).append('\n');
            if (table.foreignKeys() != null && !table.foreignKeys().isEmpty()) {
                sb.append("Foreign Keys:\n");
                for (var fk : table.foreignKeys()) {
                    sb.append("  - ").append(fk.column()).append(" -> ").append(fk.references()).append('\n');
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private List<TableSchema> introspectLiveSchema() throws SQLException {
        Map<String, TableSchema> docs = fallbackConfig.tables().stream()
                .collect(Collectors.toMap(t -> t.name().toLowerCase(Locale.ROOT), t -> t));

        List<TableSchema> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String catalog = conn.getCatalog();
            String schemaPattern = meta.getDatabaseProductName().equalsIgnoreCase("H2") ? "PUBLIC" : null;

            try (ResultSet rs = meta.getTables(catalog, schemaPattern, "%", new String[] { "TABLE" })) {
                while (rs.next()) {
                    String rawName = rs.getString("TABLE_NAME");
                    String schema = rs.getString("TABLE_SCHEM");
                    TableSchema doc = docs.get(rawName.toLowerCase(Locale.ROOT));

                    Map<String, String> colDocs = new HashMap<>();
                    if (doc != null && doc.columns() != null) {
                        doc.columns().forEach(c -> colDocs.put(c.name().toLowerCase(Locale.ROOT), c.description()));
                    }

                    List<ColumnSchema> cols = new ArrayList<>();
                    try (ResultSet cRs = meta.getColumns(catalog, schema, rawName, "%")) {
                        while (cRs.next()) {
                            String colName = cRs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT);
                            String type = cRs.getString("TYPE_NAME");
                            int size = cRs.getInt("COLUMN_SIZE");
                            if (size > 0 && type.contains("CHAR")) {
                                type += "(" + size + ")";
                            }
                            cols.add(new ColumnSchema(colName, type,
                                    colDocs.getOrDefault(colName, "Column " + colName)));
                        }
                    }

                    String pk = "id";
                    try (ResultSet pkRs = meta.getPrimaryKeys(catalog, schema, rawName)) {
                        if (pkRs.next()) {
                            pk = pkRs.getString("COLUMN_NAME").toLowerCase(Locale.ROOT);
                        }
                    }

                    List<ForeignKey> fks = new ArrayList<>();
                    try (ResultSet fkRs = meta.getImportedKeys(catalog, schema, rawName)) {
                        while (fkRs.next()) {
                            fks.add(new ForeignKey(
                                    fkRs.getString("FKCOLUMN_NAME").toLowerCase(Locale.ROOT),
                                    fkRs.getString("PKTABLE_NAME").toLowerCase(Locale.ROOT)
                                            + "(" + fkRs.getString("PKCOLUMN_NAME").toLowerCase(Locale.ROOT) + ")"));
                        }
                    }

                    String name = doc != null ? doc.name() : rawName.toLowerCase(Locale.ROOT);
                    String desc = doc != null ? doc.description() : "Database table " + name;
                    result.add(new TableSchema(name, desc, cols, pk, fks));
                }
            }
        }
        return result;
    }
}
