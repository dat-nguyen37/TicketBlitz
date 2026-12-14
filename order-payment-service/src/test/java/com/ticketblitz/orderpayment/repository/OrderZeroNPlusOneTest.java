package com.ticketblitz.orderpayment.repository;

import com.ticketblitz.orderpayment.domain.Order;
import com.ticketblitz.orderpayment.domain.OrderItem;
import com.ticketblitz.orderpayment.domain.OrderStatus;
import com.ticketblitz.orderpayment.domain.PaymentMethod;
import com.ticketblitz.orderpayment.domain.User;
import com.ticketblitz.orderpayment.domain.UserRole;
import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies Phase 6 Zero N+1 policy on paginated user orders via Hibernate Statistics.
 */
@DataJpaTest
@TestPropertySource(properties = {
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.generate_statistics=true",
        "ticketblitz.seed.enabled=false"
})
class OrderZeroNPlusOneTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private EntityManager entityManager;

    private UUID userId;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(User.builder()
                .id(UUID.randomUUID())
                .email("buyer@ticketblitz.vn")
                .passwordHash("hashed")
                .fullName("Buyer Test")
                .role(UserRole.USER)
                .build());
        userId = user.getId();

        for (int i = 1; i <= 5; i++) {
            Order order = Order.builder()
                    .id(UUID.randomUUID())
                    .orderCode("ORDZERO0" + i)
                    .userId(userId)
                    .eventId(UUID.randomUUID())
                    .eventName("Event " + i)
                    .eventVenue("Venue " + i)
                    .status(OrderStatus.ISSUED)
                    .paymentMethod(PaymentMethod.INTERNAL_WALLET)
                    .totalAmount(BigDecimal.valueOf(1_000_000))
                    .build();

            order.setItems(List.of(
                    OrderItem.builder()
                            .id(UUID.randomUUID())
                            .order(order)
                            .seatCode("A" + i)
                            .tierName("VIP")
                            .unitPrice(BigDecimal.valueOf(500_000))
                            .build(),
                    OrderItem.builder()
                            .id(UUID.randomUUID())
                            .order(order)
                            .seatCode("B" + i)
                            .tierName("Standard")
                            .unitPrice(BigDecimal.valueOf(500_000))
                            .build()
            ));
            orderRepository.save(order);
        }
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    @DisplayName("Paginated user orders loads items via @EntityGraph without N+1 queries")
    void findAllByUserId_zeroNPlusOne() {
        Statistics stats = entityManager.getEntityManagerFactory()
                .unwrap(SessionFactory.class)
                .getStatistics();
        stats.clear();

        Page<Order> page = orderRepository.findAllByUserId(userId, PageRequest.of(0, 4));
        assertThat(page.getContent()).hasSize(4);

        for (Order order : page.getContent()) {
            assertThat(order.getItems()).hasSize(2);
        }

        // 1 JOIN query for orders+items + 1 count query = at most 2 prepared statements
        assertThat(stats.getPrepareStatementCount()).isLessThanOrEqualTo(2);
    }
}
