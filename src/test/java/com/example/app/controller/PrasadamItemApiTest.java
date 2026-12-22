package com.example.app.controller;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PrasadamItemApiTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void createItem_returnsCreatedItem() throws Exception {
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100.00,\"active\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.templeId").value(1))
                .andExpect(jsonPath("$.name").value("Aravana"))
                .andExpect(jsonPath("$.price").value(100.0))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void createItem_withDailyLimit_returnsLimit() throws Exception {
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100,\"active\":true,\"dailyLimit\":500}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dailyLimit").value(500));
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Appam\",\"price\":50,\"active\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dailyLimit").doesNotExist());
    }

    @Test
    void createItem_zeroDailyLimit_returns400() throws Exception {
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100,\"active\":true,\"dailyLimit\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors[0].field").value("dailyLimit"));
    }

    @Test
    void createItem_integerPrice_isReturnedWithTwoDecimals() throws Exception {
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Unniyappam\",\"price\":100,\"active\":true}"))
                .andExpect(status().isCreated())
                .andExpect(content().string(containsString("\"price\":100.00")));
    }

    @Test
    void createItem_duplicateNameInSameTemple_returns409() throws Exception {
        createItem("Appam");

        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"appam\",\"price\":50,\"active\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Item 'appam' already exists in temple 1"));
    }

    @Test
    void createItem_nameWithSurroundingSpaces_isStrippedAndTreatedAsDuplicate() throws Exception {
        createItem("Aravana");

        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" ARAVANA \",\"price\":100,\"active\":true}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Item 'ARAVANA' already exists in temple 1"));
    }

    @Test
    void database_rejectsCaseInsensitiveDuplicateNamesEvenWithoutServiceCheck() {
        jdbcTemplate.update("INSERT INTO prasadam_item (temple_id, name, price, active) VALUES (1, 'Aravana', 100, TRUE)");

        assertThatThrownBy(() -> jdbcTemplate.update(
                "INSERT INTO prasadam_item (temple_id, name, price, active) VALUES (1, ' aravana ', 100, TRUE)"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void createItem_invalidInput_returnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":-5,\"active\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.length()").value(3));
    }

    @Test
    void createItem_unknownTemple_returns404() throws Exception {
        mockMvc.perform(post("/api/temples/99/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Aravana\",\"price\":100,\"active\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Temple 99 not found"));
    }

    @Test
    void updateItem_canDeactivateAndReprice() throws Exception {
        long id = createItem("Payasam");

        mockMvc.perform(put("/api/items/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Payasam\",\"price\":75.50,\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(75.5))
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void listItems_returnsTempleItemsSortedByName() throws Exception {
        createItem("Unniyappam");
        createItem("Aravana");

        mockMvc.perform(get("/api/temples/1/items"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Aravana"))
                .andExpect(jsonPath("$[1].name").value("Unniyappam"));
    }

    private long createItem(String name) throws Exception {
        String body = mockMvc.perform(post("/api/temples/1/items").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"price\":10,\"active\":true}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}
