package com.example.app.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.app.dto.request.CreateOrderRequest;
import com.example.app.dto.request.ItemRequest;
import com.example.app.dto.request.OrderLineRequest;
import com.example.app.entity.CollectionCounter;
import com.example.app.service.OrderService;
import com.example.app.service.PrasadamItemService;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.session_factory.statement_inspector="
        + "com.example.app.controller.CapturedSql")
@AutoConfigureMockMvc
class OrderSearchApiTest {

    private static final String PHONE_A = "9876543210";
    private static final String PHONE_B = "9123456789";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrderService orderService;

    @Autowired
    private PrasadamItemService itemService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private LocalDate tomorrow;
    private long sabarimalaItemId;
    private long guruvayurItemId;

    @BeforeEach
    void setUp() {
        deleteOrdersAndItems();
        tomorrow = LocalDate.now(clock).plusDays(1);
        sabarimalaItemId = itemService.create(1L, new ItemRequest("Aravana", new BigDecimal("100.00"), true, null)).id();
        guruvayurItemId = itemService.create(2L, new ItemRequest("Palpayasam", new BigDecimal("40.00"), true, null)).id();
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @Test
    void searchByPhone_returnsOnlyThatDevoteesOrders() throws Exception {
        List<Long> devoteeA = List.of(place(1L, PHONE_A, tomorrow), place(1L, PHONE_A, tomorrow), place(1L, PHONE_A, tomorrow));
        place(1L, PHONE_B, tomorrow);
        place(1L, PHONE_B, tomorrow);
        place(2L, PHONE_A, tomorrow);

        String body = mockMvc.perform(get("/api/temples/1/orders").param("phone", PHONE_A))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andReturn().getResponse().getContentAsString();

        List<String> phones = JsonPath.read(body, "$.items[*].phone");
        assertThat(phones).containsOnly(PHONE_A);
        assertThat(ids(body)).containsExactlyInAnyOrderElementsOf(devoteeA);
    }

    @Test
    void pageTwo_returnsNextSet_withNoRepeatsOrGaps() throws Exception {
        List<Long> placed = new ArrayList<>();
        IntStream.range(0, 25).forEach(i -> placed.add(place(1L, PHONE_A, tomorrow)));
        jdbcTemplate.update("UPDATE prasadam_order SET placed_at = ?", OffsetDateTime.now(clock));

        List<Long> pageOne = ids(fetchPage(1, 10));
        List<Long> pageTwo = ids(fetchPage(2, 10));
        List<Long> pageThree = ids(fetchPage(3, 10));
        List<Long> everything = ids(fetchPage(1, 100));

        assertThat(pageOne).hasSize(10).doesNotContainAnyElementsOf(pageTwo);
        assertThat(pageTwo).hasSize(10);
        assertThat(pageThree).hasSize(5);
        List<Long> concatenated = new ArrayList<>(pageOne);
        concatenated.addAll(pageTwo);
        concatenated.addAll(pageThree);
        assertThat(concatenated).isEqualTo(everything);
        assertThat(concatenated).isEqualTo(placed.reversed());
    }

    @Test
    void newOrderBetweenPageRequests_doesNotShiftPageTwo() throws Exception {
        List<Long> placed = new ArrayList<>();
        IntStream.range(0, 15).forEach(i -> placed.add(place(1L, PHONE_A, tomorrow)));

        String firstPage = fetchPage(1, 10, null);
        long asOf = ((Number) JsonPath.read(firstPage, "$.asOf")).longValue();
        long placedLater = place(1L, PHONE_A, tomorrow);
        List<Long> pageTwo = ids(fetchPage(2, 10, asOf));

        assertThat(asOf).isEqualTo(placed.getLast());
        assertThat(ids(firstPage)).doesNotContainAnyElementsOf(pageTwo);
        assertThat(pageTwo).hasSize(5).doesNotContain(placedLater);
        assertThat(ids(fetchPage(1, 10, null))).first().isEqualTo(placedLater);
    }

    @Test
    void search_returnsNewestFirst() throws Exception {
        long first = place(1L, PHONE_A, tomorrow);
        long second = place(1L, PHONE_A, tomorrow);

        assertThat(ids(fetchPage(1, 10))).containsExactly(second, first);
    }

    @Test
    void search_filtersByCollectionDateAndStatus() throws Exception {
        long collectTomorrow = place(1L, PHONE_A, tomorrow);
        long collectLater = place(1L, PHONE_A, tomorrow.plusDays(3));
        long cancelled = place(1L, PHONE_B, tomorrow);
        jdbcTemplate.update("UPDATE prasadam_order SET status = 'CANCELLED' WHERE id = ?", cancelled);

        String byDate = mockMvc.perform(get("/api/temples/1/orders").param("collectionDate", tomorrow.toString()))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(byDate)).containsExactlyInAnyOrder(collectTomorrow, cancelled);

        String byDateAndStatus = mockMvc.perform(get("/api/temples/1/orders")
                        .param("collectionDate", tomorrow.toString())
                        .param("status", "PLACED"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(ids(byDateAndStatus)).containsExactly(collectTomorrow).doesNotContain(collectLater);
    }

    @Test
    void search_pageBeyondEnd_returnsEmptyItems() throws Exception {
        place(1L, PHONE_A, tomorrow);

        mockMvc.perform(get("/api/temples/1/orders").param("page", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.page").value(5))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.totalPages").value(1));
    }

    @Test
    void search_invalidParameters_return400() throws Exception {
        mockMvc.perform(get("/api/temples/1/orders").param("size", "500"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("size"));
        mockMvc.perform(get("/api/temples/1/orders").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("page"));
        mockMvc.perform(get("/api/temples/1/orders").param("status", "LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'status' has an invalid value 'LOST'"));
        mockMvc.perform(get("/api/temples/1/orders").param("collectionDate", "31-12-2026"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/temples/1/orders").param("phone", "98765"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("phone"));
    }

    @Test
    void search_unknownTemple_returns404() throws Exception {
        mockMvc.perform(get("/api/temples/99/orders"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Temple 99 not found"));
    }

    @Test
    void commonSearches_useCompositeIndexes() throws Exception {
        jdbcTemplate.update("""
                INSERT INTO prasadam_order (temple_id, devotee_name, phone, collection_counter, collection_date,
                                            status, total, placed_at)
                SELECT MOD(X, 2) + 1, 'Devotee', CAST(9000000000 + X AS VARCHAR), 'PAMBA',
                       DATEADD('DAY', MOD(X, 30), CAST(? AS DATE)), 'PLACED', 100.00, CURRENT_TIMESTAMP
                FROM SYSTEM_RANGE(1, 5000)""", tomorrow);
        jdbcTemplate.execute("ANALYZE");
        long asOf = jdbcTemplate.queryForObject("SELECT MAX(id) FROM prasadam_order", Long.class);

        CapturedSql.clear();
        mockMvc.perform(get("/api/temples/1/orders").param("phone", "9000000002").param("size", "1"))
                .andExpect(status().isOk());
        assertThat(CapturedSql.against("prasadam_order")).hasSize(2).allSatisfy(sql ->
                assertThat(explain(sql, 1L, "9000000002", asOf, 0, 1)).contains("IDX_ORDER_TEMPLE_PHONE"));

        CapturedSql.clear();
        mockMvc.perform(get("/api/temples/1/orders")
                        .param("collectionDate", tomorrow.plusDays(2).toString())
                        .param("status", "PLACED"))
                .andExpect(status().isOk());
        assertThat(CapturedSql.against("prasadam_order")).hasSize(2).allSatisfy(sql ->
                assertThat(explain(sql, 1L, tomorrow.plusDays(2), "PLACED", asOf, 0, 20))
                        .contains("IDX_ORDER_TEMPLE_DATE_STATUS"));
    }

    private String explain(String sql, Object... parameters) {
        int placeholders = (int) sql.chars().filter(c -> c == '?').count();
        return jdbcTemplate.queryForObject("EXPLAIN " + sql, String.class,
                Arrays.copyOf(parameters, placeholders));
    }

    private String fetchPage(int page, int size) throws Exception {
        return fetchPage(page, size, null);
    }

    private String fetchPage(int page, int size, Long asOf) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/temples/1/orders")
                .param("page", String.valueOf(page))
                .param("size", String.valueOf(size));
        if (asOf != null) {
            request.param("asOf", String.valueOf(asOf));
        }
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(page))
                .andReturn().getResponse().getContentAsString();
    }

    private long place(long templeId, String phone, LocalDate collectionDate) {
        long itemId = templeId == 1L ? sabarimalaItemId : guruvayurItemId;
        return orderService.place(new CreateOrderRequest(
                        templeId, "Devotee", phone, CollectionCounter.PAMBA, collectionDate,
                        List.of(new OrderLineRequest(itemId, 1))))
                .id();
    }

    private static List<Long> ids(String body) {
        List<Number> ids = JsonPath.read(body, "$.items[*].id");
        return ids.stream().map(Number::longValue).toList();
    }
}
