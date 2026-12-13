package com.example.tasktracker.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.support.FixedClockTestConfig;

class TaskCompletionPersistenceApiTest extends AbstractApiTest {

    @Autowired
    private TaskRepository tasks;

    private Instant completedAt(long id) {
        return tasks.findById(id).orElseThrow().getCompletedAt();
    }

    @Test
    void completionTimeIsRecordedOnceWhenTaskMovesToDone() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        assertThat(completedAt(id)).isNull();

        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        assertThat(completedAt(id)).isEqualTo(Instant.parse("2026-12-03T08:51:59.450Z"));
        assertThat(completedAt(id)).isEqualTo(FixedClockTestConfig.NOW);

        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isConflict());
        assertThat(completedAt(id)).isEqualTo(FixedClockTestConfig.NOW);
    }

    @Test
    void rejectedTransitionsRecordNothing() throws Exception {
        long id = createTask("Docs");
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isConflict());
        assertThat(completedAt(id)).isNull();
    }

    @Test
    void responsesShowCompletionTimeOnlyOnceDone() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long id = createTask("Docs");
        getJson("/tasks/" + id).andExpect(jsonPath("$.completedAt").value(org.hamcrest.Matchers.nullValue()));
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value(org.hamcrest.Matchers.nullValue()));
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));
        getJson("/tasks/" + id).andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));
        getJson("/tasks?status=DONE").andExpect(jsonPath("$[0].completedAt").value("2026-12-03T08:51:59.450Z"));
        putJson("/tasks/" + id + "/title", "{\"title\":\"x\"}").andExpect(status().isConflict());
        getJson("/tasks/" + id).andExpect(jsonPath("$.completedAt").value("2026-12-03T08:51:59.450Z"));
    }

    @Test
    void tasksDoneBeforeTheFeatureHaveNoCompletionTime() throws Exception {
        com.example.tasktracker.domain.Task legacy = new com.example.tasktracker.domain.Task();
        legacy.setTitle("old");
        legacy.setStatus(com.example.tasktracker.domain.TaskStatus.DONE);
        legacy.setCreatedAt(Instant.parse("2026-11-01T00:00:00Z"));
        long id = tasks.save(legacy).getId();
        getJson("/tasks/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").value(org.hamcrest.Matchers.nullValue()));
    }
}