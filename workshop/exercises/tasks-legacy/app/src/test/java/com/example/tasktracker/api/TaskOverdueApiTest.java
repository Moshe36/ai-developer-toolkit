package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.TaskRepository;

class TaskOverdueApiTest extends AbstractApiTest {

    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private long seed(String title, Instant due, TaskStatus status, Long assigneeId) {
        Task task = new Task();
        task.setTitle(title);
        task.setStatus(status);
        task.setDueDate(due);
        task.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        if (assigneeId != null) {
            task.setAssignee(members.findById(assigneeId).orElseThrow());
        }
        return tasks.save(task).getId();
    }

    @Test
    void overdueFlagAndFilterFollowTheDefinition() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long yesterday = seed("yesterday", Instant.parse("2026-12-02T23:59:59Z"), TaskStatus.TODO, null);
        seed("earlier today", Instant.parse("2026-12-03T00:00:00Z"), TaskStatus.TODO, null);
        seed("later", Instant.parse("2026-12-31T00:00:00Z"), TaskStatus.TODO, null);
        seed("no due", null, TaskStatus.TODO, null);
        seed("done", Instant.parse("2026-11-01T00:00:00Z"), TaskStatus.DONE, ada);
        long mine = seed("mine", Instant.parse("2026-11-01T00:00:00Z"), TaskStatus.IN_PROGRESS, ada);

        getJson("/tasks").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(6))
                .andExpect(jsonPath("$[0].overdue").value(true)).andExpect(jsonPath("$[1].overdue").value(false))
                .andExpect(jsonPath("$[2].overdue").value(false)).andExpect(jsonPath("$[3].overdue").value(false))
                .andExpect(jsonPath("$[4].overdue").value(false)).andExpect(jsonPath("$[5].overdue").value(true));
        getJson("/tasks?overdue=true").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(yesterday)).andExpect(jsonPath("$[1].id").value(mine));
        getJson("/tasks?overdue=false").andExpect(jsonPath("$.length()").value(6));
        getJson("/tasks?overdue=true&assigneeId=" + ada).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(mine));
        getJson("/tasks?overdue=true&unassigned=true").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(yesterday));
        getJson("/tasks?overdue=true&status=IN_PROGRESS").andExpect(jsonPath("$.length()").value(1));
        getJson("/tasks?overdue=true&status=DONE").andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks/" + mine).andExpect(jsonPath("$.overdue").value(true));
    }

    @Test
    void invalidOverdueValueIsRejected() throws Exception {
        getJson("/tasks?overdue=maybe").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "overdue"));
    }

    @Test
    void newTaskIsNotOverdue() throws Exception {
        long id = createTask("fresh");
        getJson("/tasks/" + id).andExpect(jsonPath("$.overdue").value(false));
    }
}
