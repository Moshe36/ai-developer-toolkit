package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TaskDescriptionCreateApiTest extends AbstractApiTest {

    @Test
    void createWithDescriptionReturnsItOnCreateAndGet() throws Exception {
        String body = postJson("/tasks", "{\"title\":\"Docs\",\"description\":\"Longer details\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Longer details"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();

        getJson("/tasks/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Longer details"));
        getJson("/tasks").andExpect(jsonPath("$[0].description").value("Longer details"));
    }

    @Test
    void missingNullAndEmptyDescriptionAreReturnedAsNull() throws Exception {
        postJson("/tasks", "{\"title\":\"A\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()));
        postJson("/tasks", "{\"title\":\"B\",\"description\":null}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()));
        postJson("/tasks", "{\"title\":\"C\",\"description\":\"\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void descriptionOfExactlyTheMaximumIsAccepted() throws Exception {
        postJson("/tasks", "{\"title\":\"Max\",\"description\":\"" + "x".repeat(2000) + "\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("x".repeat(2000)));
    }

    @Test
    void tooLongDescriptionIsRejectedAndNothingIsStored() throws Exception {
        postJson("/tasks", "{\"title\":\"Long\",\"description\":\"" + "x".repeat(2001) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "description"));
        getJson("/tasks").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void blankTitleStillFailsOnTitle() throws Exception {
        postJson("/tasks", "{\"title\":\" \",\"description\":\"ok\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "title"));
    }
}