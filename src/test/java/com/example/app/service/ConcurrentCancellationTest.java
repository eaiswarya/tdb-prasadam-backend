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
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;

@SpringBootTest
class ConcurrentCancellationTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private PrasadamItemService itemService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private long orderId;

    @BeforeEach
    void setUp() {
        deleteOrdersAndItems();
        long itemId = itemService.create(1L, new ItemRequest("Aravana", new BigDecimal("100.00"), true, 5)).id();
        orderId = orderService.place(new CreateOrderRequest(1L, "Devotee", "9876543210", CollectionCounter.PAMBA,
                LocalDate.now(clock).plusDays(1), List.of(new OrderLineRequest(itemId, 1)))).id();
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @RepeatedTest(3)
    void twoSimultaneousCancels_exactlyOneSucceeds() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger cancelled = new AtomicInteger();
        Queue<String> rejections = new ConcurrentLinkedQueue<>();

        List<Future<?>> futures = IntStream.range(0, 2).<Future<?>>mapToObj(i -> pool.submit(() -> {
            start.await();
            try {
                orderService.cancel(orderId);
                cancelled.incrementAndGet();
            } catch (ConflictException alreadyCancelled) {
                rejections.add(alreadyCancelled.getMessage());
            }
            return null;
        })).toList();
        start.countDown();
        for (Future<?> future : futures) {
            future.get(30, TimeUnit.SECONDS);
        }
        pool.shutdown();

        assertThat(cancelled).hasValue(1);
        assertThat(rejections).containsExactly("Order %d is already cancelled".formatted(orderId));
    }
}
