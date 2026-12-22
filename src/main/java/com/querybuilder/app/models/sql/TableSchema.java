package com.querybuilder.app.models.sql;

import java.util.List;

/**
 * Represents the schema of a SQL table, including its name, description, columns, primary key, and foreign keys.
 *
 * @param name        The name of the table.
 * @param description A brief description of the table's purpose or contents.
 * @param columns     A list of ColumnSchema objects representing the columns in the table.
 * @param primaryKey  The name of the primary key column in the table.
 * @param foreignKeys A list of ForeignKey objects representing the foreign key constraints in the table.
 */
public record TableSchema(
        String name,
        String description,
        List<ColumnSchema> columns,
        String primaryKey,
        List<ForeignKey> foreignKeys
) {}
