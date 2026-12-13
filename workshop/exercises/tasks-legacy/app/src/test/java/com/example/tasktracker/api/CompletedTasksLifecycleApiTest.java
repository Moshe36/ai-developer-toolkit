package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class CompletedTasksLifecycleApiTest extends AbstractApiTest {

    private static final String TODAY = "/reports/completed-tasks?start=2026-12-03&end=2026-12-03";

    private long doneTaskOf(long memberId, String title) throws Exception {
        long task = createTask(title);
        putJson("/tasks/" + task + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + task + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));
        return task;
    }

    @Test
    void reportFollowsCompletionAndReopeningPerMember() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        long first = doneTaskOf(ada, "one");
        doneTaskOf(ada, "two");
        doneTaskOf(bob, "three");
        long open = createTask("still open");
        putJson("/tasks/" + open + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());

        getJson(TODAY).andExpect(jsonPath("$.total").value(3));
        getJson(TODAY + "&assigneeId=" + ada).andExpect(jsonPath("$.total").value(2));
        getJson(TODAY + "&assigneeId=" + bob).andExpect(jsonPath("$.total").value(1));

        postJson("/tasks/" + first + "/reopen", "").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value(org.hamcrest.Matchers.nullValue()));

        getJson(TODAY).andExpect(jsonPath("$.total").value(2));
        getJson(TODAY + "&assigneeId=" + ada).andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void completingAgainAfterReopenCountsTheTaskOnceMore() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long task = doneTaskOf(ada, "again");
        postJson("/tasks/" + task + "/reopen", "").andExpect(status().isOk());
        getJson(TODAY).andExpect(jsonPath("$.total").value(0));

        putJson("/tasks/" + task + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());

        getJson(TODAY).andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.days[0].completed").value(1));
    }

    @Test
    void renamingTheMemberDoesNotChangeTheReport() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        doneTaskOf(ada, "kept");
        putJson("/members/" + ada + "/name", "{\"name\":\"Ada King\"}").andExpect(status().isOk());

        getJson(TODAY + "&assigneeId=" + ada).andExpect(jsonPath("$.total").value(1));
    }
}
