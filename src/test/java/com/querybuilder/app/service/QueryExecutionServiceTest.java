package com.querybuilder.app.service;

import com.querybuilder.app.exception.UnsafeSqlException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class QueryExecutionServiceTest {

    @Autowired
    private QueryExecutionService queryExecutionService;

    @Test
    void executesValidSelectQueryAgainstSeededDatabase() {
        var result = queryExecutionService.executeReadOnlyQuery(
                "SELECT username, status FROM users WHERE status = 'active' ORDER BY username;"
        );

        assertThat(result.executed()).isTrue();
        assertThat(result.error()).isNull();
        assertThat(result.columns()).containsExactly("USERNAME", "STATUS");
        assertThat(result.rowCount()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void allowsKeywordInsideSingleQuotedStringLiteral() {
        var result = queryExecutionService.executeReadOnlyQuery(
                "SELECT id, name FROM products WHERE name = 'drop'"
        );

        assertThat(result.executed()).isTrue();
        assertThat(result.rowCount()).isZero();
    }

    @Test
    void blocksDmlAndDdlStatements() {
        assertThatThrownBy(() -> queryExecutionService.executeReadOnlyQuery("DELETE FROM users"))
                .isInstanceOf(UnsafeSqlException.class);
        assertThatThrownBy(() -> queryExecutionService.executeReadOnlyQuery("DROP TABLE orders"))
                .isInstanceOf(UnsafeSqlException.class);
        assertThatThrownBy(() -> queryExecutionService.executeReadOnlyQuery("UPDATE users SET status = 'inactive'"))
                .isInstanceOf(UnsafeSqlException.class);
        assertThatThrownBy(() -> queryExecutionService.executeReadOnlyQuery("SELECT * FROM users; DROP TABLE users"))
                .isInstanceOf(UnsafeSqlException.class);
    }

    @Test
    void returnsFailureResultForInvalidSqlSyntax() {
        var result = queryExecutionService.executeReadOnlyQuery(
                "SELECT nonexistent_col FROM users"
        );

        assertThat(result.executed()).isFalse();
        assertThat(result.error()).isNotBlank();
    }
}
