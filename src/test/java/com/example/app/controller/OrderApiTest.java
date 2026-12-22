package com.example.app.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.jdbc.JdbcTestUtils;

@SpringBootTest
@AutoConfigureMockMvc
class OrderApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
    void orderTotal_twoAravanaAt100_oneAppamAt50_is250() throws Exception {
        long aravana = createItem(1, "Aravana", "100.00", true);
        long appam = createItem(1, "Appam", "50.00", true);

        String body = placeOrder(orderJson(1, tomorrow, line(aravana, 2), line(appam, 1)))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"total\":250.00")))
                .andExpect(content().string(containsString("\"lineTotal\":200.00")))
                .andExpect(jsonPath("$.status").value("PLACED"))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.lines[?(@.itemName == 'Aravana')].lineTotal").value(200.0))
                .andExpect(jsonPath("$.lines[?(@.itemName == 'Appam')].lineTotal").value(50.0))
                .andReturn().getResponse().getContentAsString();

        long orderId = ((Number) JsonPath.read(body, "$.id")).longValue();
        mockMvc.perform(get("/api/orders/" + orderId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"total\":250.00")))
                .andExpect(jsonPath("$.lines.length()").value(2))
                .andExpect(jsonPath("$.devoteeName").value("Ramesh"))
                .andExpect(jsonPath("$.phone").value("9876543210"))
                .andExpect(jsonPath("$.counter").value("PAMBA"))
                .andExpect(jsonPath("$.collectionDate").value(tomorrow.toString()));
    }

    @Test
    void placeOrder_inactiveItem_isRejectedWith409() throws Exception {
        long inactive = createItem(1, "Ada Pradhaman", "80.00", false);

        placeOrder(orderJson(1, tomorrow, line(inactive, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Item 'Ada Pradhaman' is not active"));
    }

    @Test
    void placeOrder_itemDeactivatedAfterCreation_isRejected() throws Exception {
        long payasam = createItem(1, "Payasam", "60.00", true);
        mockMvc.perform(put("/api/items/" + payasam).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Payasam\",\"price\":60,\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        placeOrder(orderJson(1, tomorrow, line(payasam, 1)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Item 'Payasam' is not active"));
    }

    @Test
    void placeOrder_priceChangeLater_keepsOriginalTotal() throws Exception {
        long aravana = createItem(1, "Aravana", "100.00", true);
        String body = placeOrder(orderJson(1, tomorrow, line(aravana, 1)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long orderId = ((Number) JsonPath.read(body, "$.id")).longValue();

        mockMvc.perform(put("/api/items/" + aravana).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":150,\"active\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/temples/1/items"))
                .andExpect(content().string(containsString("\"price\":150.00")));

        mockMvc.perform(get("/api/orders/" + orderId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"total\":100.00")))
                .andExpect(content().string(containsString("\"unitPrice\":100.00")));
    }

    @Test
    void placeOrder_duplicateItemLines_areMergedIntoOneLine() throws Exception {
        long appam = createItem(1, "Appam", "50.00", true);

        placeOrder(orderJson(1, tomorrow, line(appam, 1), line(appam, 2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lines.length()").value(1))
                .andExpect(jsonPath("$.lines[0].quantity").value(3))
                .andExpect(jsonPath("$.total").value(150.0));
    }

    @Test
    void placeOrder_invalidInput_returnsFieldErrors() throws Exception {
        String json = """
                {"templeId":1,"devoteeName":"","phone":"12345","counter":"PAMBA",
                 "collectionDate":"%s","items":[{"itemId":1,"quantity":0}]}""".formatted(tomorrow);

        placeOrder(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'devoteeName')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'phone')]").exists())
                .andExpect(jsonPath("$.fieldErrors[?(@.field == 'items[0].quantity')]").exists());
    }

    @Test
    void placeOrder_noItems_returns400() throws Exception {
        placeOrder(orderJson(1, tomorrow))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("items"));
    }

    @Test
    void placeOrder_unknownCounter_returnsMalformedRequest() throws Exception {
        long appam = createItem(1, "Appam", "50.00", true);
        String json = orderJson(1, tomorrow, line(appam, 1)).replace("PAMBA", "MARS");

        placeOrder(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Malformed JSON request"));
    }

    @Test
    void placeOrder_pastCollectionDate_returns400() throws Exception {
        long appam = createItem(1, "Appam", "50.00", true);

        placeOrder(orderJson(1, LocalDate.now(clock).minusDays(1), line(appam, 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Collection date must be today or later"));
    }

    @Test
    void placeOrder_itemFromAnotherTemple_returns404() throws Exception {
        long guruvayurItem = createItem(2, "Palpayasam", "40.00", true);

        placeOrder(orderJson(1, tomorrow, line(guruvayurItem, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Item %d not found in temple 1".formatted(guruvayurItem)));
    }

    @Test
    void placeOrder_unknownTemple_returns404() throws Exception {
        placeOrder(orderJson(99, tomorrow, line(1, 1)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Temple 99 not found"));
    }

    @Test
    void getOrder_unknownId_returns404() throws Exception {
        mockMvc.perform(get("/api/orders/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Order 999999 not found"))
                .andExpect(jsonPath("$.path").value("/api/orders/999999"));
    }

    private ResultActions placeOrder(String json) throws Exception {
        return mockMvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private long createItem(long templeId, String name, String price, boolean active) throws Exception {
        String body = mockMvc.perform(post("/api/temples/" + templeId + "/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"%s\",\"price\":%s,\"active\":%s}".formatted(name, price, active)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String line(long itemId, int quantity) {
        return "{\"itemId\":%d,\"quantity\":%d}".formatted(itemId, quantity);
    }

    private static String orderJson(long templeId, LocalDate collectionDate, String... lines) {
        return """
                {"templeId":%d,"devoteeName":"Ramesh","phone":"9876543210","counter":"PAMBA",
                 "collectionDate":"%s","items":[%s]}""".formatted(templeId, collectionDate, String.join(",", lines));
    }
}
