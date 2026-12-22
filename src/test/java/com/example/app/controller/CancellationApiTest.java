package com.example.app.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class CancellationApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private LocalDate tomorrow;
    private long aravana;

    @BeforeEach
    void setUp() throws Exception {
        deleteOrdersAndItems();
        tomorrow = LocalDate.now(clock).plusDays(1);
        String body = mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100,\"active\":true,\"dailyLimit\":5}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        aravana = ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @AfterEach
    void deleteOrdersAndItems() {
        JdbcTestUtils.deleteFromTables(jdbcTemplate, "order_line", "prasadam_order", "prasadam_item");
    }

    @Test
    void cancelOrder_marksItCancelledAndFreesItsDailyLimit() throws Exception {
        long orderId = orderId(placeOrder(5).andExpect(status().isCreated()));
        placeOrder(1).andExpect(status().isConflict());

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.cancelledAt").exists());
        mockMvc.perform(get("/api/orders/" + orderId))
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        placeOrder(5).andExpect(status().isCreated());
    }

    @Test
    void cancelOrder_twice_returns409() throws Exception {
        long orderId = orderId(placeOrder(1).andExpect(status().isCreated()));
        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")).andExpect(status().isOk());

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order %d is already cancelled".formatted(orderId)));
    }

    @Test
    void cancelOrder_afterCollectionDateHasPassed_returns409() throws Exception {
        long orderId = orderId(placeOrder(1).andExpect(status().isCreated()));
        jdbcTemplate.update("UPDATE prasadam_order SET collection_date = ? WHERE id = ?",
                LocalDate.now(clock).minusDays(1), orderId);

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Order %d can no longer be cancelled: collection date %s has passed"
                        .formatted(orderId, LocalDate.now(clock).minusDays(1))));
    }

    @Test
    void cancelOrder_onCollectionDayItself_isAllowed() throws Exception {
        long orderId = orderId(placeOrder(1).andExpect(status().isCreated()));
        jdbcTemplate.update("UPDATE prasadam_order SET collection_date = ? WHERE id = ?", LocalDate.now(clock), orderId);

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel")).andExpect(status().isOk());
    }

    @Test
    void cancelOrder_unknownId_returns404() throws Exception {
        mockMvc.perform(post("/api/orders/999999/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order 999999 not found"));
    }

    private ResultActions placeOrder(int quantity) throws Exception {
        String json = """
                {"templeId":1,"devoteeName":"Ramesh","phone":"9876543210","counter":"PAMBA",
                 "collectionDate":"%s","items":[{"itemId":%d,"quantity":%d}]}""".formatted(tomorrow, aravana, quantity);
        return mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static long orderId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }
}
