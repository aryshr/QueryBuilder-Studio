package com.querybuilder.app.models.sql;

import java.util.List;

/**
 * Represents the configuration for SQL table schemas, containing a list of TableSchema objects.
 *
 * @param tables A list of TableSchema objects representing the schemas of the SQL tables.
 */
public record TableSchemaConfig(
        List<TableSchema> tables
) {}
