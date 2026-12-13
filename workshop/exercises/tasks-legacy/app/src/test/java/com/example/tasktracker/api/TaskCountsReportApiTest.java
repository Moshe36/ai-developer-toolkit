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

class TaskCountsReportApiTest extends AbstractApiTest {

    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private void seed(Instant due, TaskStatus status, Long assigneeId) {
        Task task = new Task();
        task.setTitle("t");
        task.setStatus(status);
        task.setDueDate(due);
        task.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        if (assigneeId != null) {
            task.setAssignee(members.findById(assigneeId).orElseThrow());
        }
        tasks.save(task);
    }

    @Test
    void emptyReportContainsEveryStatusWithZero() throws Exception {
        getJson("/reports/task-counts").andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(0))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(0))
                .andExpect(jsonPath("$.byStatus.DONE").value(0))
                .andExpect(jsonPath("$.unassigned").value(0))
                .andExpect(jsonPath("$.overdue").value(0))
                .andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void reportCountsStatusesUnassignedAndOverdue() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        Instant past = Instant.parse("2026-12-02T23:59:59Z");
        seed(past, TaskStatus.TODO, null);
        seed(null, TaskStatus.TODO, null);
        seed(null, TaskStatus.TODO, bob);
        seed(past, TaskStatus.IN_PROGRESS, ada);
        seed(past, TaskStatus.DONE, ada);

        getJson("/reports/task-counts").andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(3))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.unassigned").value(2))
                .andExpect(jsonPath("$.overdue").value(2));
        getJson("/reports/task-counts?assigneeId=" + ada).andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(0))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(1))
                .andExpect(jsonPath("$.unassigned").value(0))
                .andExpect(jsonPath("$.overdue").value(1));
    }

    @Test
    void reportReflectsCurrentData() throws Exception {
        getJson("/reports/task-counts").andExpect(jsonPath("$.byStatus.TODO").value(0));
        createTask("one");
        getJson("/reports/task-counts").andExpect(jsonPath("$.byStatus.TODO").value(1))
                .andExpect(jsonPath("$.unassigned").value(1));
    }

    @Test
    void memberWithoutTasksGivesZeros() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        createTask("unowned");
        getJson("/reports/task-counts?assigneeId=" + ada).andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(0))
                .andExpect(jsonPath("$.unassigned").value(0))
                .andExpect(jsonPath("$.overdue").value(0));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        getJson("/reports/task-counts?assigneeId=999").andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "assigneeId"));
    }

    @Test
    void nonNumericAssigneeIsRejected() throws Exception {
        getJson("/reports/task-counts?assigneeId=abc").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "assigneeId"));
    }
}
