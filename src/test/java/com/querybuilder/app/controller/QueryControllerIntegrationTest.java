package com.querybuilder.app.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.ai.mode=offline")
@AutoConfigureMockMvc
class QueryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void generateQueryFromJsonReturnsSqlAndLiveExecutedRows() throws Exception {
        mockMvc.perform(post("/v1/query/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                        "{\"query\": \"Get all active users who made purchases in the last 30 days\", \"execute\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sqlQuery").isNotEmpty())
                .andExpect(jsonPath("$.identifiedTables", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.generationMode", is("OFFLINE_FALLBACK")))
                .andExpect(jsonPath("$.executed", is(true)))
                .andExpect(jsonPath("$.rowCount", greaterThan(0)))
                .andExpect(jsonPath("$.rows", hasSize(greaterThan(0))));
    }

    @Test
    void generateQueryFromPlainTextRemainsSupported() throws Exception {
        mockMvc.perform(post("/v1/query/generate")
                .contentType(MediaType.TEXT_PLAIN)
                .content("List electronics products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executed", is(true)))
                .andExpect(jsonPath("$.rowCount", greaterThan(0)));
    }

    @Test
    void generateQueryRejectsBlankInputWith400() throws Exception {
        mockMvc.perform(post("/v1/query/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\": \"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status", is(400)))
                .andExpect(jsonPath("$.error", is("Validation Failed")));
    }

    @Test
    void statusEndpointReportsReadiness() throws Exception {
        mockMvc.perform(get("/v1/query/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status", is("UP")))
                .andExpect(jsonPath("$.tablesAvailable", is(4)));
    }

    @Test
    void schemaEndpointReturnsLiveIntrospectedTables() throws Exception {
        mockMvc.perform(get("/v1/schema/tables"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void schemaEndpointReturns400ForUnknownTable() throws Exception {
        mockMvc.perform(get("/v1/schema/tables/nonexistent"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rootServesInteractiveWebUi() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("index.html"));

        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("QueryBuilder Studio")));
    }

    @Test
    void blocksDestructiveQueriesWith422() throws Exception {
        mockMvc.perform(post("/v1/query/generate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"query\": \"Delete all users from the users table\", \"execute\": true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status", is(422)))
                .andExpect(jsonPath("$.error", is("Unsafe SQL Blocked")));
    }
}
