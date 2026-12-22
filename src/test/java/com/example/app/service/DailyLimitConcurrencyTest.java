package com.example.app.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.dto.request.CreateOrderRequest;
import com.example.app.dto.request.ItemRequest;
import com.example.app.dto.request.OrderLineRequest;
import com.example.app.entity.CollectionCounter;
import com.example.app.exception.ConflictException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;

@SpringBootTest
class DailyLimitConcurrencyTest {

    private static final int SIMULTANEOUS_ORDERS = 20;
    private static final int DAILY_LIMIT = 5;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PrasadamItemService itemService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private long itemId;
    private LocalDate collectionDate;

    @BeforeEach
    void setUp() {
        deleteOrdersAndItems();
        collectionDate = LocalDate.now(clock).plusDays(1);
        itemId = itemService.create(1L, new ItemRequest("Aravana", new BigDecimal("100.00"), true, DAILY_LIMIT)).id();
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @RepeatedTest(3)
    void twentySimultaneousOrders_limitFive_exactlyFiveSucceed() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(SIMULTANEOUS_ORDERS);
        CountDownLatch ready = new CountDownLatch(SIMULTANEOUS_ORDERS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger rejected = new AtomicInteger();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < SIMULTANEOUS_ORDERS; i++) {
            futures.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    orderService.place(orderForOne());
                    succeeded.incrementAndGet();
                } catch (ConflictException limitReached) {
                    rejected.incrementAndGet();
                }
                return null;
            }));
        }
        ready.await();
        start.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(succeeded).hasValue(DAILY_LIMIT);
        assertThat(rejected).hasValue(SIMULTANEOUS_ORDERS - DAILY_LIMIT);
        assertThat(jdbcTemplate.queryForObject(
                "SELECT SUM(quantity) FROM order_line WHERE item_id = ?", Integer.class, itemId))
                .isEqualTo(DAILY_LIMIT);
    }

    private CreateOrderRequest orderForOne() {
        return new CreateOrderRequest(1L, "Devotee", "9876543210", CollectionCounter.PAMBA, collectionDate,
                List.of(new OrderLineRequest(itemId, 1)));
    }
}
