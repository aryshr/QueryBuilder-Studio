package com.querybuilder.app.service.helper;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Deterministic natural-language-to-SQL fallback used when OpenAI is unconfigured or unreachable
 * (e.g., offline viva demonstrations). Generates standard SQL compatible with H2, MySQL, and PostgreSQL.
 */
@Component
public class OfflineSqlFallbackService {

    public List<String> identifyRelevantTables(String userQuery) {
        String q = normalize(userQuery);
        List<String> tables = new ArrayList<>();

        if (containsAny(q, "user", "users", "customer", "customers", "account", "accounts", "buyer", "buyers", "spent", "spend")) {
            tables.add("users");
        }
        if (containsAny(q, "order_item", "order item", "line item", "quantity", "sold", "top selling", "best selling", "purchased product")) {
            if (!tables.contains("orders")) {
                tables.add("orders");
            }
            tables.add("order_items");
            if (!tables.contains("products")) {
                tables.add("products");
            }
        }
        if (containsAny(q, "order", "orders", "purchase", "purchases", "revenue", "sales", "amount", "pending", "shipped", "delivered", "cancelled")) {
            if (!tables.contains("orders")) {
                tables.add("orders");
            }
            if (containsAny(q, "user", "customer", "active", "who", "buyer") && !tables.contains("users")) {
                tables.add(0, "users");
            }
        }
        if (containsAny(q, "product", "products", "catalog", "price", "stock", "inventory", "category", "electronics", "accessories", "books")) {
            if (!tables.contains("products")) {
                tables.add("products");
            }
        }

        if (tables.isEmpty()) {
            tables.add("users");
        }
        return tables;
    }

    public String generateSql(String userQuery, List<String> identifiedTables) {
        String q = normalize(userQuery);

        // 1. Active users who made purchases / placed orders (optionally within last N days)
        if (containsAny(q, "user", "customer") && containsAny(q, "order", "purchase", "bought")) {
            if (containsAny(q, "total", "spent", "spend", "sum", "most", "top")) {
                return """
                        SELECT u.id, u.username, u.email, COUNT(o.id) AS total_orders, COALESCE(SUM(o.total_amount), 0) AS total_spent
                        FROM users u
                        JOIN orders o ON u.id = o.user_id
                        GROUP BY u.id, u.username, u.email
                        ORDER BY total_spent DESC""";
            }
            if (containsAny(q, "30 day", "last month", "recent")) {
                String statusClause = q.contains("active") ? "u.status = 'active' AND " : "";
                return "SELECT DISTINCT u.id, u.username, u.email, u.status, o.order_date, o.total_amount\n"
                        + "FROM users u\n"
                        + "JOIN orders o ON u.id = o.user_id\n"
                        + "WHERE " + statusClause + "o.order_date >= DATEADD('DAY', -30, CURRENT_TIMESTAMP)\n"
                        + "ORDER BY o.order_date DESC";
            }
            String activeFilter = q.contains("active") ? "\nWHERE u.status = 'active'" : "";
            return "SELECT DISTINCT u.id, u.username, u.email, u.status\n"
                    + "FROM users u\n"
                    + "JOIN orders o ON u.id = o.user_id"
                    + activeFilter
                    + "\nORDER BY u.id";
        }

        // 2. Top-selling or ordered products (joins products, order_items, orders)
        if (containsAny(q, "product", "item") && containsAny(q, "sold", "selling", "popular", "top", "revenue", "ordered", "quantity")) {
            return """
                    SELECT p.id, p.name, p.category, SUM(oi.quantity) AS units_sold, SUM(oi.quantity * oi.unit_price) AS revenue
                    FROM products p
                    JOIN order_items oi ON p.id = oi.product_id
                    GROUP BY p.id, p.name, p.category
                    ORDER BY units_sold DESC, revenue DESC""";
        }

        // 3. Detailed order line items
        if (containsAny(q, "order_item", "order item", "line item", "order detail")) {
            return """
                    SELECT o.id AS order_id, u.username, p.name AS product_name, oi.quantity, oi.unit_price, o.status
                    FROM order_items oi
                    JOIN orders o ON oi.order_id = o.id
                    JOIN users u ON o.user_id = u.id
                    JOIN products p ON oi.product_id = p.id
                    ORDER BY o.id""";
        }

        // 4. Orders queries (revenue, counts, statuses)
        if (identifiedTables.contains("orders") && !identifiedTables.contains("products")) {
            if (containsAny(q, "revenue", "total sales", "sum", "average", "avg")) {
                return """
                        SELECT status, COUNT(*) AS order_count, SUM(total_amount) AS total_revenue, ROUND(AVG(total_amount), 2) AS avg_order_value
                        FROM orders
                        GROUP BY status
                        ORDER BY total_revenue DESC""";
            }
            for (String status : List.of("pending", "shipped", "delivered", "cancelled")) {
                if (q.contains(status)) {
                    return "SELECT o.id, o.user_id, o.order_date, o.total_amount, o.status\n"
                            + "FROM orders o\n"
                            + "WHERE o.status = '" + status + "'\n"
                            + "ORDER BY o.order_date DESC";
                }
            }
            return """
                    SELECT o.id, o.user_id, o.order_date, o.total_amount, o.status
                    FROM orders o
                    ORDER BY o.order_date DESC""";
        }

        // 5. Products queries (category, low stock, price)
        if (identifiedTables.contains("products")) {
            if (containsAny(q, "low stock", "out of stock", "stock")) {
                return """
                        SELECT id, name, category, price, stock_quantity
                        FROM products
                        WHERE stock_quantity < 20
                        ORDER BY stock_quantity ASC""";
            }
            for (String category : List.of("Electronics", "Accessories", "Books")) {
                if (q.contains(category.toLowerCase(Locale.ROOT))) {
                    return "SELECT id, name, category, price, stock_quantity\n"
                            + "FROM products\n"
                            + "WHERE LOWER(category) = '" + category.toLowerCase(Locale.ROOT) + "'\n"
                            + "ORDER BY price DESC";
                }
            }
            if (containsAny(q, "expensive", "highest price", "top")) {
                return """
                        SELECT id, name, category, price, stock_quantity
                        FROM products
                        ORDER BY price DESC""";
            }
            return """
                    SELECT id, name, category, price, stock_quantity
                    FROM products
                    ORDER BY id""";
        }

        // 6. Users queries (status, count, list)
        if (containsAny(q, "count", "how many")) {
            return "SELECT status, COUNT(*) AS user_count FROM users GROUP BY status";
        }
        for (String status : List.of("active", "inactive", "suspended")) {
            if (q.contains(status)) {
                return "SELECT id, username, email, created_at, status\n"
                        + "FROM users\n"
                        + "WHERE status = '" + status + "'\n"
                        + "ORDER BY id";
            }
        }

        String primaryTable = identifiedTables.isEmpty() ? "users" : identifiedTables.get(0);
        return "SELECT * FROM " + primaryTable + " LIMIT 20";
    }

    private String normalize(String input) {
        return input == null ? "" : input.toLowerCase(Locale.ROOT).trim();
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
