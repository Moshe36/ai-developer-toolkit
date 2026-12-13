package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TaskUnassignApiTest extends AbstractApiTest {

    private long assignedTask() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        return taskId;
    }

    @Test
    void unassignReturnsTaskWithoutAssignee() throws Exception {
        long taskId = assignedTask();
        mvc.perform(delete("/tasks/" + taskId + "/assignee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee").value(org.hamcrest.Matchers.nullValue()));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.assignee").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void unassignWithoutAssigneeIsAccepted() throws Exception {
        long taskId = createTask("Docs");
        mvc.perform(delete("/tasks/" + taskId + "/assignee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void unassignInProgressTaskIsConflict() throws Exception {
        long taskId = assignedTask();
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        mvc.perform(delete("/tasks/" + taskId + "/assignee"))
                .andExpect(status().isConflict())
                .andExpect(error("TASK_IN_PROGRESS", null));
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.assignee.name").value("Ada"));
    }

    @Test
    void unassignDoneTaskIsConflict() throws Exception {
        long taskId = assignedTask();
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        mvc.perform(delete("/tasks/" + taskId + "/assignee"))
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
    }

    @Test
    void unassignUnknownTaskIsNotFound() throws Exception {
        mvc.perform(delete("/tasks/9999/assignee"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void unassignWithNonNumericIdIsInvalidParameter() throws Exception {
        mvc.perform(delete("/tasks/abc/assignee"))
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
