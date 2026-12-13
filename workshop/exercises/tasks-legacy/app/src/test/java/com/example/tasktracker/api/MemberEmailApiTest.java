package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class MemberEmailApiTest extends AbstractApiTest {

    @Test
    void changesEmailAndKeepsTasks() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/members/" + memberId + "/email", "{\"email\":\"ada@new.example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(memberId))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.email").value("ada@new.example.com"));
        getJson("/members").andExpect(jsonPath("$[0].email").value("ada@new.example.com"));
        getJson("/tasks/" + taskId)
                .andExpect(jsonPath("$.assignee.id").value(memberId))
                .andExpect(jsonPath("$.assignee.email").value("ada@new.example.com"));
        getJson("/tasks?assigneeId=" + memberId).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void oldEmailIsFreedAfterChange() throws Exception {
        long adaId = createMember("Ada", "ada@example.com");
        putJson("/members/" + adaId + "/email", "{\"email\":\"ada@new.example.com\"}").andExpect(status().isOk());
        createMember("Other", "ADA@example.com");
    }

    @Test
    void ownEmailIsAcceptedIncludingCaseChange() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        putJson("/members/" + memberId + "/email", "{\"email\":\"ada@example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        putJson("/members/" + memberId + "/email", "{\"email\":\"Ada@Example.COM\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("Ada@Example.COM"));
        postJson("/members", "{\"name\":\"Other\",\"email\":\"ada@example.com\"}")
                .andExpect(status().isConflict())
                .andExpect(error("EMAIL_TAKEN", "email"));
    }

    @Test
    void emailOfAnotherMemberIsTakenIgnoringCase() throws Exception {
        createMember("Ada", "ada@example.com");
        long bobId = createMember("Bob", "bob@example.com");
        putJson("/members/" + bobId + "/email", "{\"email\":\"ADA@example.com\"}")
                .andExpect(status().isConflict())
                .andExpect(error("EMAIL_TAKEN", "email"));
        getJson("/members").andExpect(jsonPath("$[1].email").value("bob@example.com"));
    }

    @Test
    void blankMissingAndMalformedEmailAreValidationFailed() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        for (String body : new String[] {"{\"email\":\"  \"}", "{}", "{\"email\":null}",
                "{\"email\":\"not-an-email\"}"}) {
            putJson("/members/" + memberId + "/email", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(error("VALIDATION_FAILED", "email"));
        }
        getJson("/members").andExpect(jsonPath("$[0].email").value("ada@example.com"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        mvc.perform(put("/members/" + memberId + "/email").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        putJson("/members/9999/email", "{\"email\":\"x@example.com\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/members/abc/email", "{\"email\":\"x@example.com\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
