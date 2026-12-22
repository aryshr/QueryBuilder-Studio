package com.querybuilder.app;

import com.querybuilder.app.repository.OrderItemRepository;
import com.querybuilder.app.repository.OrderRepository;
import com.querybuilder.app.repository.ProductRepository;
import com.querybuilder.app.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class QueryBuilderApplicationTests {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private OrderItemRepository orderItemRepository;

    @Test
    void contextLoadsAndSeedsLiveDatabaseTables() {
        assertThat(userRepository.count()).isGreaterThanOrEqualTo(5);
        assertThat(productRepository.count()).isGreaterThanOrEqualTo(5);
        assertThat(orderRepository.count()).isGreaterThanOrEqualTo(5);
        assertThat(orderItemRepository.count()).isGreaterThanOrEqualTo(7);
    }
}
