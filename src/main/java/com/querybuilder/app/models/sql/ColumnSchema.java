package com.querybuilder.app.models.sql;

/**
 * Represents the schema of a column in a SQL table, including its name, data type, and description.
 *
 * @param name        The name of the column.
 * @param type        The data type of the column (e.g., VARCHAR, INT).
 * @param description A brief description of the column's purpose or contents.
 */
public record ColumnSchema(
        String name,
        String type,
        String description
) {}
