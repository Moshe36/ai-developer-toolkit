package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class TaskDueDateChangeApiTest extends AbstractApiTest {

    private static final String DATE = "2026-12-31T17:00:00Z";

    private long doneTask(String dueDateJson) throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        String body = postJson("/tasks", "{\"title\":\"Docs\",\"dueDate\":" + dueDateJson + "}")
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        return id;
    }

    @Test
    void setsAndChangesDueDate() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.dueDate").value(DATE));
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"2027-01-15T09:30:00Z\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value("2027-01-15T09:30:00Z"));
        getJson("/tasks/" + id).andExpect(jsonPath("$.dueDate").value("2027-01-15T09:30:00Z"));
    }

    @Test
    void doesNotAffectStatusOrAssignee() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.name").value("Ada"));
    }

    @Test
    void nullDueDateRemovesIt() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":null}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
    }

    @Test
    void pastDueDateIsRejectedAndKeepsOldValue() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"2026-12-03T08:51:59.449Z\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "dueDate"));
        getJson("/tasks/" + id).andExpect(jsonPath("$.dueDate").value(DATE));
    }

    @Test
    void dueDateEqualToNowIsAccepted() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"2026-12-03T08:51:59.450Z\"}")
                .andExpect(status().isOk());
    }

    @Test
    void malformedDueDateAndMissingBodyAreMalformedRequests() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"soon\"}")
                .andExpect(status().isBadRequest()).andExpect(error("MALFORMED_REQUEST", null));
        putJson("/tasks/" + id + "/due-date", "")
                .andExpect(status().isBadRequest()).andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        putJson("/tasks/999/due-date", "{\"dueDate\":\"" + DATE + "\"}")
                .andExpect(status().isNotFound()).andExpect(error("NOT_FOUND", null));
        mvc.perform(delete("/tasks/999/due-date"))
                .andExpect(status().isNotFound()).andExpect(error("NOT_FOUND", null));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        putJson("/tasks/abc/due-date", "{\"dueDate\":\"" + DATE + "\"}")
                .andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "id"));
    }

    @Test
    void deleteRemovesDueDateAndIsAcceptedWhenNoneIsSet() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}").andExpect(status().isOk());
        mvc.perform(delete("/tasks/" + id + "/due-date"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
        mvc.perform(delete("/tasks/" + id + "/due-date"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
        getJson("/tasks/" + id).andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
    }

    @Test
    void doneTaskDueDateIsFrozen() throws Exception {
        long id = doneTask("\"" + DATE + "\"");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"2027-01-15T09:30:00Z\"}")
                .andExpect(status().isConflict()).andExpect(error("TASK_ALREADY_DONE", null));
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":null}")
                .andExpect(status().isConflict()).andExpect(error("TASK_ALREADY_DONE", null));
        mvc.perform(delete("/tasks/" + id + "/due-date"))
                .andExpect(status().isConflict()).andExpect(error("TASK_ALREADY_DONE", null));
        getJson("/tasks/" + id).andExpect(jsonPath("$.dueDate").value(DATE));
    }

    @Test
    void doneTaskWithoutDueDateCannotGetOne() throws Exception {
        long id = doneTask("null");
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"" + DATE + "\"}")
                .andExpect(status().isConflict()).andExpect(error("TASK_ALREADY_DONE", null));
        getJson("/tasks/" + id).andExpect(jsonPath("$.dueDate").value(Matchers.nullValue()));
    }
}
