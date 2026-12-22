package com.example.app.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.app.controller.CapturedSql;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.example.app.controller.CapturedSql")
class OrderedQuantityQueryPlanTest {

    @Autowired
    private OrderRepository orderRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private LocalDate firstDay;
    private long itemId;

    @BeforeEach
    void setUp() {
        deleteOrdersAndItems();
        firstDay = LocalDate.now(clock).plusDays(1);
        jdbcTemplate.update("INSERT INTO prasadam_item (temple_id, name, price, active, daily_limit)"
                + " VALUES (1, 'Aravana', 100.00, TRUE, 500)");
        itemId = jdbcTemplate.queryForObject("SELECT id FROM prasadam_item WHERE name = 'Aravana'", Long.class);
        jdbcTemplate.update("""
                INSERT INTO prasadam_order (temple_id, devotee_name, phone, collection_counter, collection_date,
                                            status, total, placed_at)
                SELECT MOD(X, 2) + 1, 'Devotee', CAST(9000000000 + X AS VARCHAR), 'PAMBA',
                       DATEADD('DAY', MOD(X, 60), CAST(? AS DATE)), 'PLACED', 200.00, CURRENT_TIMESTAMP
                FROM SYSTEM_RANGE(1, 6000)""", firstDay);
        jdbcTemplate.update("""
                INSERT INTO order_line (order_id, item_id, item_name, quantity, unit_price, line_total)
                SELECT id, ?, 'Aravana', 2, 100.00, 200.00 FROM prasadam_order""", itemId);
        jdbcTemplate.execute("ANALYZE");
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @Test
    void orderedQuantity_readsOneTempleDayThroughTheDateIndex() {
        LocalDate day = firstDay.plusDays(2);
        CapturedSql.clear();

        long ordered = orderRepository.orderedQuantity(1L, day, itemId);

        List<String> statements = CapturedSql.against("prasadam_order");
        assertThat(statements).hasSize(1);
        String sql = statements.getFirst();
        int placeholders = (int) sql.chars().filter(c -> c == '?').count();
        String plan = jdbcTemplate.queryForObject("EXPLAIN " + sql, String.class,
                Arrays.copyOf(new Object[] {1L, day, itemId}, placeholders));

        assertThat(plan).contains("IDX_ORDER_TEMPLE_DATE_STATUS: TEMPLE_ID = ?1").contains("ORDER_ID = PO1_0.ID */");
        assertThat(ordered).isEqualTo(100L * 2);
    }
}
