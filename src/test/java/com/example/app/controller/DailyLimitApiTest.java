package com.example.app.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
class DailyLimitApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private LocalDate tomorrow;

    @BeforeEach
    void setUp() {
        deleteOrdersAndItems();
        tomorrow = LocalDate.now(clock).plusDays(1);
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @Test
    void dailyLimitFive_fourOrdered_orderForTwoRejected_orderForOneSucceeds() throws Exception {
        long aravana = createItem("Aravana", 5);
        placeOrder(tomorrow, line(aravana, 4)).andExpect(status().isCreated());

        placeOrder(tomorrow, line(aravana, 2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Daily limit reached for 'Aravana' on %s: 1 of 5 left".formatted(tomorrow)));

        placeOrder(tomorrow, line(aravana, 1)).andExpect(status().isCreated());
        placeOrder(tomorrow, line(aravana, 1)).andExpect(status().isConflict());
    }

    @Test
    void dailyLimit_isPerCollectionDate() throws Exception {
        long aravana = createItem("Aravana", 5);
        placeOrder(tomorrow, line(aravana, 5)).andExpect(status().isCreated());

        placeOrder(tomorrow.plusDays(1), line(aravana, 5)).andExpect(status().isCreated());
    }

    @Test
    void dailyLimit_multiItemOrderIsRejectedAsAWhole() throws Exception {
        long aravana = createItem("Aravana", 5);
        long appam = createItem("Appam", 2);

        placeOrder(tomorrow, line(aravana, 1), line(appam, 3)).andExpect(status().isConflict());

        placeOrder(tomorrow, line(aravana, 5)).andExpect(status().isCreated());
    }

    @Test
    void dailyLimit_duplicateLinesAreSummedBeforeChecking() throws Exception {
        long aravana = createItem("Aravana", 5);

        placeOrder(tomorrow, line(aravana, 3), line(aravana, 3)).andExpect(status().isConflict());
    }

    @Test
    void itemWithoutDailyLimit_isNeverRejectedForQuantity() throws Exception {
        long appam = createItem("Appam", null);

        placeOrder(tomorrow, line(appam, 100)).andExpect(status().isCreated());
        placeOrder(tomorrow, line(appam, 100)).andExpect(status().isCreated());
    }

    @Test
    void cancelledOrders_doNotCountTowardsTheLimit() throws Exception {
        long aravana = createItem("Aravana", 5);
        long orderId = orderId(placeOrder(tomorrow, line(aravana, 5)).andExpect(status().isCreated()));
        jdbcTemplate.update("UPDATE prasadam_order SET status = 'CANCELLED' WHERE id = ?", orderId);

        placeOrder(tomorrow, line(aravana, 5)).andExpect(status().isCreated());
    }

    @Test
    void raisingTheLimit_allowsMoreOrders() throws Exception {
        long aravana = createItem("Aravana", 5);
        placeOrder(tomorrow, line(aravana, 5)).andExpect(status().isCreated());

        mockMvc.perform(put("/api/items/" + aravana).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100,\"active\":true,\"dailyLimit\":6}"))
                .andExpect(status().isOk());

        placeOrder(tomorrow, line(aravana, 1)).andExpect(status().isCreated());
    }

    private long createItem(String name, Integer dailyLimit) throws Exception {
        String limit = dailyLimit == null ? "" : ",\"dailyLimit\":" + dailyLimit;
        String body = mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"price\":100,\"active\":true%s}".formatted(name, limit)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private ResultActions placeOrder(LocalDate collectionDate, String... lines) throws Exception {
        String json = """
                {"templeId":1,"devoteeName":"Ramesh","phone":"9876543210","counter":"SANNIDHANAM",
                 "collectionDate":"%s","items":[%s]}""".formatted(collectionDate, String.join(",", lines));
        return mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long orderId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private static String line(long itemId, int quantity) {
        return "{\"itemId\":%d,\"quantity\":%d}".formatted(itemId, quantity);
    }
}
