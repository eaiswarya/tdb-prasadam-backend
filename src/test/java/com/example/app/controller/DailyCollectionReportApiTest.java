package com.example.app.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class DailyCollectionReportApiTest {

    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Instant JAN_16_0015_IST = Instant.parse("2026-01-15T18:45:00Z");
    private static final Instant JAN_15_2359_IST = Instant.parse("2026-01-15T18:29:00Z");
    private static final Instant JAN_16_MIDNIGHT_IST = Instant.parse("2026-01-15T18:30:00Z");
    private static final Instant JUST_BEFORE_JAN_16_IST = Instant.parse("2026-01-15T18:29:59.999999Z");
    private static final Instant JAN_16_1000_IST = Instant.parse("2026-01-16T04:30:00Z");
    private static final String COLLECTION_DATE = "2026-01-20";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private Clock clock;

    private long aravana;
    private long appam;

    @BeforeEach
    void setUp() throws Exception {
        deleteOrdersAndItems();
        when(clock.getZone()).thenReturn(IST);
        now(JAN_16_1000_IST);
        aravana = createItem(1, "Aravana", "10.10", 5);
        appam = createItem(1, "Appam", "0.20", null);
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @Test
    void cancelledOrder_isExcludedFromReport_andFreesDailyLimit() throws Exception {
        placeOrder(1, line(aravana, 2));
        long cancelled = placeOrder(1, line(aravana, 3), line(appam, 1));
        mockMvc.perform(post("/api/orders/" + cancelled + "/cancel")).andExpect(status().isOk());

        mockMvc.perform(get("/api/temples/1/reports/daily-collection").param("date", "2026-01-16"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].itemName").value("Aravana"))
                .andExpect(jsonPath("$.items[0].quantity").value(2))
                .andExpect(jsonPath("$.items[0].orderCount").value(1))
                .andExpect(content().string(containsString("\"totalAmount\":20.20")));

        placeOrder(1, line(aravana, 3));
    }

    @Test
    void orderPlacedAt0015Ist_isCountedOnThatDate() throws Exception {
        now(JAN_16_0015_IST);
        placeOrder(1, line(aravana, 1));
        now(JAN_15_2359_IST);
        placeOrder(1, line(appam, 1));

        String jan16 = report("2026-01-16");
        String jan15 = report("2026-01-15");

        assertThat(JsonPath.<List<String>>read(jan16, "$.items[*].itemName")).containsExactly("Aravana");
        assertThat(jan16).contains("\"totalAmount\":10.10").contains("\"timeZone\":\"Asia/Kolkata\"");
        assertThat(JsonPath.<List<String>>read(jan15, "$.items[*].itemName")).containsExactly("Appam");
        assertThat(jan15).contains("\"totalAmount\":0.20");
    }

    @Test
    void orderAtExactlyMidnightIst_belongsToTheNewDayOnly() throws Exception {
        now(JAN_16_MIDNIGHT_IST);
        placeOrder(1, line(aravana, 1));
        now(JUST_BEFORE_JAN_16_IST);
        placeOrder(1, line(appam, 1));

        assertThat(report("2026-01-16")).contains("\"totalAmount\":10.10").doesNotContain("Appam");
        assertThat(report("2026-01-15")).contains("\"totalAmount\":0.20").doesNotContain("Aravana");
    }

    @Test
    void reportTotal_equalsSumOfItemTotals() throws Exception {
        placeOrder(1, line(aravana, 3), line(appam, 1));
        placeOrder(1, line(appam, 2));
        placeOrder(2, line(createItem(2, "Palpayasam", "40.00", null), 1));

        String body = report("2026-01-16");

        List<Number> amounts = JsonPath.read(body, "$.items[*].amount");
        BigDecimal sumOfItems = amounts.stream()
                .map(amount -> new BigDecimal(amount.toString()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(new BigDecimal(JsonPath.read(body, "$.totalAmount").toString()))
                .isEqualByComparingTo(sumOfItems)
                .isEqualByComparingTo("30.90");
        assertThat(body).contains("\"totalAmount\":30.90")
                .contains("\"amount\":30.30")
                .contains("\"amount\":0.60");
        assertThat(JsonPath.<List<Integer>>read(body, "$.items[*].quantity")).containsExactly(3, 3);
    }

    @Test
    void report_showsItemNameAsOrdered_evenAfterRename() throws Exception {
        placeOrder(1, line(aravana, 1));
        mockMvc.perform(put("/api/items/" + aravana).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana 500g\",\"price\":12.00,\"active\":true,\"dailyLimit\":5}"))
                .andExpect(status().isOk());

        String body = report("2026-01-16");

        assertThat(JsonPath.<List<String>>read(body, "$.items[*].itemName")).containsExactly("Aravana");
        assertThat(body).contains("\"totalAmount\":10.10");
    }

    @Test
    void report_withNoOrders_returnsZeroTotal() throws Exception {
        mockMvc.perform(get("/api/temples/1/reports/daily-collection").param("date", "2026-01-01"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(content().string(containsString("\"totalAmount\":0.00")));
    }

    @Test
    void report_invalidRequests_useStandardErrors() throws Exception {
        mockMvc.perform(get("/api/temples/99/reports/daily-collection").param("date", "2026-01-16"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Temple 99 not found"));
        mockMvc.perform(get("/api/temples/1/reports/daily-collection"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'date' is required"));
        mockMvc.perform(get("/api/temples/1/reports/daily-collection").param("date", "16-01-2026"))
                .andExpect(status().isBadRequest());
    }

    private void now(Instant instant) {
        when(clock.instant()).thenReturn(instant);
    }

    private String report(String date) throws Exception {
        return mockMvc.perform(get("/api/temples/1/reports/daily-collection").param("date", date))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private long createItem(long templeId, String name, String price, Integer dailyLimit) throws Exception {
        String limit = dailyLimit == null ? "" : ",\"dailyLimit\":" + dailyLimit;
        String body = mockMvc.perform(post("/api/temples/" + templeId + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"price\":%s,\"active\":true%s}".formatted(name, price, limit)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long placeOrder(long templeId, String... lines) throws Exception {
        String json = """
                {"templeId":%d,"devoteeName":"Ramesh","phone":"9876543210","counter":"PAMBA",
                 "collectionDate":"%s","items":[%s]}""".formatted(templeId, COLLECTION_DATE, String.join(",", lines));
        String body = mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String line(long itemId, int quantity) {
        return "{\"itemId\":%d,\"quantity\":%d}".formatted(itemId, quantity);
    }
}
