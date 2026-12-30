package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TaskPriorityApiTest extends AbstractApiTest {

    @Test
    void newTaskDefaultsToMedium() throws Exception {
        postJson("/tasks", "{\"title\":\"Docs\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void priorityCanBeGivenOnCreationAndIsShownOnGetAndList() throws Exception {
        long id = ((Number) com.jayway.jsonpath.JsonPath.read(
                postJson("/tasks", "{\"title\":\"Docs\",\"priority\":\"HIGH\"}")
                        .andExpect(status().isCreated())
                        .andExpect(jsonPath("$.priority").value("HIGH"))
                        .andReturn().getResponse().getContentAsString(),
                "$.id")).longValue();
        getJson("/tasks/" + id).andExpect(jsonPath("$.priority").value("HIGH"));
        getJson("/tasks").andExpect(jsonPath("$[0].priority").value("HIGH"));
    }

    @Test
    void unknownPriorityOnCreationIsRejected() throws Exception {
        postJson("/tasks", "{\"title\":\"Docs\",\"priority\":\"URGENT\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
        getJson("/tasks").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void priorityCanBeChangedAndNothingElseMoves() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/priority", "{\"priority\":\"LOW\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("LOW"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.name").value("Ada"))
                .andExpect(jsonPath("$.title").value("Docs"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.priority").value("LOW"));
        putJson("/tasks/" + taskId + "/priority", "{\"priority\":\"LOW\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("LOW"));
    }

    @Test
    void otherChangesKeepThePriority() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/priority", "{\"priority\":\"HIGH\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/title", "{\"title\":\"New\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void missingPriorityIsValidationFailed() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/priority", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "priority"));
    }

    @Test
    void unknownPriorityIsMalformedRequest() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/priority", "{\"priority\":\"URGENT\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long taskId = createTask("Docs");
        mvc.perform(put("/tasks/" + taskId + "/priority").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void doneTaskPriorityIsFrozen() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/priority", "{\"priority\":\"HIGH\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.priority").value("MEDIUM"));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        putJson("/tasks/9999/priority", "{\"priority\":\"HIGH\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/tasks/abc/priority", "{\"priority\":\"HIGH\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
