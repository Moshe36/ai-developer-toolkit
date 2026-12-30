package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class CommentAddApiTest extends AbstractApiTest {

    private String body(Long authorId, String text) {
        return "{\"authorId\":" + authorId + ",\"text\":\"" + text + "\"}";
    }

    @Test
    void addCommentReturnsCreatedCommentWithAuthorAndClockTime() throws Exception {
        long memberId = createMember("Ada Lovelace", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(memberId, "Looks good to me"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.taskId").value(taskId))
                .andExpect(jsonPath("$.author.id").value(memberId))
                .andExpect(jsonPath("$.author.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.author.email").value("ada@example.com"))
                .andExpect(jsonPath("$.text").value("Looks good to me"))
                .andExpect(jsonPath("$.createdAt").value("2026-12-03T08:51:59.450Z"))
                .andExpect(jsonPath("$.length()").value(5));
    }

    @Test
    void addCommentDoesNotChangeTheTask() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(memberId, "Note")).andExpect(status().isCreated());
        getJson("/tasks/" + taskId)
                .andExpect(jsonPath("$.title").value("Docs"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee").doesNotExist());
    }

    @Test
    void commentCanBeAddedToDoneTask() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        postJson("/tasks/" + taskId + "/comments", body(memberId, "Shipped"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Shipped"));
    }

    @Test
    void textOfExactlyTheLimitIsAccepted() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(memberId, "x".repeat(1000)))
                .andExpect(status().isCreated());
    }

    @Test
    void textOverTheLimitIsValidationFailed() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(memberId, "x".repeat(1001)))
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "text"));
    }

    @Test
    void blankTextIsValidationFailed() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(memberId, "   "))
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "text"));
    }

    @Test
    void missingTextIsValidationFailed() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", "{\"authorId\":" + memberId + "}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "text"));
    }

    @Test
    void missingAuthorIdIsValidationFailed() throws Exception {
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", "{\"text\":\"Hello\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "authorId"));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        postJson("/tasks/9999/comments", body(memberId, "Hello"))
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", null));
    }

    @Test
    void unknownAuthorIsNotFoundOnAuthorId() throws Exception {
        long taskId = createTask("Docs");
        postJson("/tasks/" + taskId + "/comments", body(9999L, "Hello"))
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "authorId"));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long taskId = createTask("Docs");
        mvc.perform(post("/tasks/" + taskId + "/comments").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void nonNumericTaskIdIsInvalidParameter() throws Exception {
        postJson("/tasks/abc/comments", "{\"authorId\":1,\"text\":\"Hello\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
