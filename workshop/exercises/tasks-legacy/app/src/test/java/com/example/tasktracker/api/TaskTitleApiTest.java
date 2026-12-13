package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TaskTitleApiTest extends AbstractApiTest {

    @Test
    void changeTitleReturnsUpdatedTaskAndKeepsStatusAndAssignee() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Wrtie docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/title", "{\"title\":\"Write the docs\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.title").value("Write the docs"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.name").value("Ada"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.title").value("Write the docs"));
    }

    @Test
    void blankTitleIsValidationFailed() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/title", "{\"title\":\"  \"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "title"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.title").value("Docs"));
    }

    @Test
    void missingTitleIsValidationFailed() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/title", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "title"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long taskId = createTask("Docs");
        mvc.perform(put("/tasks/" + taskId + "/title").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void doneTaskTitleIsFrozen() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/title", "{\"title\":\"New\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.title").value("Docs"));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        putJson("/tasks/9999/title", "{\"title\":\"New\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/tasks/abc/title", "{\"title\":\"New\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
