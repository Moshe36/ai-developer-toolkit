package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class TaskReopenApiTest extends AbstractApiTest {

    private long doneTask(long memberId) throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        return id;
    }

    @Test
    void reopenMovesDoneTaskToTodoAndClearsCompletionTime() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/description", "{\"description\":\"details\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/priority", "{\"priority\":\"HIGH\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/due-date", "{\"dueDate\":\"2026-12-31T17:00:00Z\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));

        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.completedAt").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.assignee.id").value(ada))
                .andExpect(jsonPath("$.title").value("Docs"))
                .andExpect(jsonPath("$.description").value("details"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.dueDate").value("2026-12-31T17:00:00Z"));
        getJson("/tasks/" + id).andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.completedAt").value(Matchers.nullValue()));
    }

    @Test
    void reopenedTaskIsEditableAgainAndCanBeCompletedAgain() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = doneTask(ada);
        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isOk());
        putJson("/tasks/" + id + "/title", "{\"title\":\"New\"}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));
    }

    @Test
    void reopenedTaskIsSubjectToTheWipLimitAgain() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        putJson("/members/" + ada + "/wip-limit", "{\"wipLimit\":1}").andExpect(status().isOk());
        long done = doneTask(ada);
        long busy = createTask("Busy");
        putJson("/tasks/" + busy + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + busy + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());

        mvc.perform(post("/tasks/" + done + "/reopen")).andExpect(status().isOk());
        putJson("/tasks/" + done + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null));
    }

    @Test
    void reopeningATaskThatIsNotDoneIsAConflict() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = createTask("Docs");
        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_DONE", null));
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_DONE", null));
        getJson("/tasks/" + id).andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void reopeningTwiceIsAConflictTheSecondTime() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = doneTask(ada);
        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isOk());
        mvc.perform(post("/tasks/" + id + "/reopen")).andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_DONE", null));
    }

    @Test
    void reopeningUnknownTaskIsNotFound() throws Exception {
        mvc.perform(post("/tasks/999/reopen")).andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", null));
    }

    @Test
    void reopeningWithNonNumericIdIsInvalidParameter() throws Exception {
        mvc.perform(post("/tasks/abc/reopen")).andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }
}
