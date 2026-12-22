package com.querybuilder.app.models.sql;

/**
 * Represents a foreign key constraint in a SQL table, including the column that is the foreign key and the reference it points to.
 *
 * @param column     The name of the column that is the foreign key.
 * @param references The reference that the foreign key points to, typically in the format "table(column)".
 */
public record ForeignKey(
        String column,
        String references
) {}
