package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class MemberNameApiTest extends AbstractApiTest {

    @Test
    void changesNameAndTasksShowItImmediately() throws Exception {
        long memberId = createMember("Ada Lovelace", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/members/" + memberId + "/name", "{\"name\":\"Ada King\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(memberId))
                .andExpect(jsonPath("$.name").value("Ada King"))
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        getJson("/members").andExpect(jsonPath("$[0].name").value("Ada King"));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.assignee.name").value("Ada King"));
        getJson("/tasks?assigneeId=" + memberId).andExpect(jsonPath("$[0].assignee.name").value("Ada King"));
    }

    @Test
    void blankMissingAndNullNameAreValidationFailed() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        for (String body : new String[] {"{\"name\":\"  \"}", "{\"name\":\"\"}", "{}", "{\"name\":null}"}) {
            putJson("/members/" + memberId + "/name", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(error("VALIDATION_FAILED", "name"));
        }
        getJson("/members").andExpect(jsonPath("$[0].name").value("Ada"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        mvc.perform(put("/members/" + memberId + "/name").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        putJson("/members/9999/name", "{\"name\":\"X\"}")
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "memberId"));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/members/abc/name", "{\"name\":\"X\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
