package com.querybuilder.app.exception;

/**
 * Thrown when generated SQL violates read-only execution policies (e.g., DML/DDL or multi-statement SQL).
 */
public class UnsafeSqlException extends RuntimeException {
    public UnsafeSqlException(String message) {
        super(message);
    }
}
