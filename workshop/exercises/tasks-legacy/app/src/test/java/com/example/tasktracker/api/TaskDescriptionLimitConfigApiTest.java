package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.limits.max-description-length=5")
class TaskDescriptionLimitConfigApiTest extends AbstractApiTest {

    @Test
    void configuredLimitAppliesOnCreateAndEdit() throws Exception {
        postJson("/tasks", "{\"title\":\"A\",\"description\":\"12345\"}").andExpect(status().isCreated());
        postJson("/tasks", "{\"title\":\"B\",\"description\":\"123456\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "description"))
                .andExpect(jsonPath("$.message").value("Field 'description' must be at most 5 characters."));
        long id = createTask("C");
        putJson("/tasks/" + id + "/description", "{\"description\":\"123456\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "description"));
        putJson("/tasks/" + id + "/description", "{\"description\":\"12345\"}").andExpect(status().isOk());
    }
}