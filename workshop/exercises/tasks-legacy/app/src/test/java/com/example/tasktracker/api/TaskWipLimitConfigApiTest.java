package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "tasktracker.wip.max-in-progress-per-member=2")
class TaskWipLimitConfigApiTest extends AbstractApiTest {

    @Test
    void configuredLimitApplies() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        for (int i = 0; i < 2; i++) {
            long taskId = createTask("T" + i);
            putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
            putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        }
        long third = createTask("T3");
        putJson("/tasks/" + third + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + third + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null))
                .andExpect(jsonPath("$.message").value("Member " + ada + " already has 2 tasks in progress."));
    }
}