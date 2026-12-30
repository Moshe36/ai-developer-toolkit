package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class TaskDueDateCreateApiTest extends AbstractApiTest {

    @Test
    void createsTaskWithDueDateAndReturnsItEverywhere() throws Exception {
        String body = postJson("/tasks", "{\"title\":\"Docs\",\"dueDate\":\"2026-12-31T17:00:00Z\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2026-12-31T17:00:00Z"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();

        getJson("/tasks/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value("2026-12-31T17:00:00Z"));
        getJson("/tasks").andExpect(jsonPath("$[0].dueDate").value("2026-12-31T17:00:00Z"));
    }

    @Test
    void dueDateIsNullWhenMissingOrExplicitlyNull() throws Exception {
        postJson("/tasks", "{\"title\":\"A\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
        postJson("/tasks", "{\"title\":\"B\",\"dueDate\":null}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
    }

    @Test
    void dueDateInThePastIsRejected() throws Exception {
        postJson("/tasks", "{\"title\":\"A\",\"dueDate\":\"2026-12-03T08:51:59.449Z\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "dueDate"));
        getJson("/tasks").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void dueDateEqualToNowIsAccepted() throws Exception {
        postJson("/tasks", "{\"title\":\"A\",\"dueDate\":\"2026-12-03T08:51:59.450Z\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2026-12-03T08:51:59.450Z"));
    }

    @Test
    void malformedDueDateIsMalformedRequest() throws Exception {
        postJson("/tasks", "{\"title\":\"A\",\"dueDate\":\"tomorrow\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }
}
