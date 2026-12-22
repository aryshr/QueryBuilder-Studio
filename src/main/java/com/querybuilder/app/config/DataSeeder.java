package com.querybuilder.app.config;

import com.querybuilder.app.entity.Order;
import com.querybuilder.app.entity.OrderItem;
import com.querybuilder.app.entity.Product;
import com.querybuilder.app.entity.User;
import com.querybuilder.app.repository.OrderItemRepository;
import com.querybuilder.app.repository.OrderRepository;
import com.querybuilder.app.repository.ProductRepository;
import com.querybuilder.app.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds realistic sample records on startup when the database is empty
 * so generated SQL queries return live rows immediately during demonstrations.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (userRepository.count() > 0) {
            log.info("Database already contains {} users; skipping seed.", userRepository.count());
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        User aryan = userRepository.save(User.builder()
                .username("aryan_sharma")
                .email("aryan.sharma@example.com")
                .createdAt(now.minusDays(180))
                .status("active")
                .build());

        User priya = userRepository.save(User.builder()
                .username("priya_verma")
                .email("priya.verma@example.com")
                .createdAt(now.minusDays(120))
                .status("active")
                .build());

        User rohan = userRepository.save(User.builder()
                .username("rohan_mehta")
                .email("rohan.mehta@example.com")
                .createdAt(now.minusDays(90))
                .status("active")
                .build());

        User neha = userRepository.save(User.builder()
                .username("neha_kapoor")
                .email("neha.kapoor@example.com")
                .createdAt(now.minusDays(200))
                .status("inactive")
                .build());

        User kabir = userRepository.save(User.builder()
                .username("kabir_singh")
                .email("kabir.singh@example.com")
                .createdAt(now.minusDays(60))
                .status("suspended")
                .build());

        Product laptop = productRepository.save(Product.builder()
                .name("ProBook 14 Laptop")
                .category("Electronics")
                .price(new BigDecimal("899.99"))
                .stockQuantity(18)
                .build());

        Product headphones = productRepository.save(Product.builder()
                .name("NoiseCancel Wireless Headphones")
                .category("Electronics")
                .price(new BigDecimal("199.50"))
                .stockQuantity(42)
                .build());

        Product keyboard = productRepository.save(Product.builder()
                .name("Mechanical Keyboard RGB")
                .category("Accessories")
                .price(new BigDecimal("89.00"))
                .stockQuantity(7)
                .build());

        Product mouse = productRepository.save(Product.builder()
                .name("Ergonomic Wireless Mouse")
                .category("Accessories")
                .price(new BigDecimal("45.00"))
                .stockQuantity(65)
                .build());

        Product sqlBook = productRepository.save(Product.builder()
                .name("Mastering SQL & Databases")
                .category("Books")
                .price(new BigDecimal("39.99"))
                .stockQuantity(30)
                .build());

        Order order1 = orderRepository.save(Order.builder()
                .user(aryan)
                .orderDate(now.minusDays(4))
                .totalAmount(new BigDecimal("1099.49"))
                .status("delivered")
                .build());

        Order order2 = orderRepository.save(Order.builder()
                .user(priya)
                .orderDate(now.minusDays(10))
                .totalAmount(new BigDecimal("134.00"))
                .status("shipped")
                .build());

        Order order3 = orderRepository.save(Order.builder()
                .user(aryan)
                .orderDate(now.minusDays(22))
                .totalAmount(new BigDecimal("79.98"))
                .status("delivered")
                .build());

        Order order4 = orderRepository.save(Order.builder()
                .user(rohan)
                .orderDate(now.minusDays(2))
                .totalAmount(new BigDecimal("899.99"))
                .status("pending")
                .build());

        Order order5 = orderRepository.save(Order.builder()
                .user(neha)
                .orderDate(now.minusDays(55))
                .totalAmount(new BigDecimal("199.50"))
                .status("cancelled")
                .build());

        orderItemRepository.saveAll(List.of(
                OrderItem.builder().order(order1).product(laptop).quantity(1).unitPrice(new BigDecimal("899.99")).build(),
                OrderItem.builder().order(order1).product(headphones).quantity(1).unitPrice(new BigDecimal("199.50")).build(),
                OrderItem.builder().order(order2).product(keyboard).quantity(1).unitPrice(new BigDecimal("89.00")).build(),
                OrderItem.builder().order(order2).product(mouse).quantity(1).unitPrice(new BigDecimal("45.00")).build(),
                OrderItem.builder().order(order3).product(sqlBook).quantity(2).unitPrice(new BigDecimal("39.99")).build(),
                OrderItem.builder().order(order4).product(laptop).quantity(1).unitPrice(new BigDecimal("899.99")).build(),
                OrderItem.builder().order(order5).product(headphones).quantity(1).unitPrice(new BigDecimal("199.50")).build()
        ));

        log.info("Seeded sample data: {} users, {} products, {} orders, {} order_items.",
                userRepository.count(), productRepository.count(),
                orderRepository.count(), orderItemRepository.count());
    }
}
