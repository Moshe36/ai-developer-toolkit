package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class TaskDescriptionApiTest extends AbstractApiTest {

    @Test
    void setDescriptionKeepsTitleStatusAndAssignee() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"Longer details of the work\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.title").value("Docs"))
                .andExpect(jsonPath("$.description").value("Longer details of the work"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.name").value("Ada"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.description").value("Longer details of the work"));
    }

    @Test
    void changeReplacesPreviousDescription() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"one\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"two\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.description").value("two"));
    }

    @Test
    void emptyNullOrMissingDescriptionClearsIt() throws Exception {
        long taskId = createTask("Docs");
        for (String body : new String[] {"{\"description\":\"\"}", "{\"description\":null}", "{}"}) {
            putJson("/tasks/" + taskId + "/description", "{\"description\":\"something\"}").andExpect(status().isOk());
            putJson("/tasks/" + taskId + "/description", body)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.description").value(Matchers.nullValue()));
            getJson("/tasks/" + taskId).andExpect(jsonPath("$.description").value(Matchers.nullValue()));
        }
    }

    @Test
    void maximumLengthIsAcceptedAndLongerIsValidationFailed() throws Exception {
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"" + "z".repeat(2000) + "\"}")
                .andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"" + "z".repeat(2001) + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "description"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.description").value("z".repeat(2000)));
    }

    @Test
    void doneTaskDescriptionIsFrozen() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"before\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/description", "{\"description\":\"after\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
        putJson("/tasks/" + taskId + "/description", "{\"description\":null}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.description").value("before"));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        putJson("/tasks/9999/description", "{\"description\":\"x\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long taskId = createTask("Docs");
        mvc.perform(put("/tasks/" + taskId + "/description").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/tasks/abc/description", "{\"description\":\"x\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}