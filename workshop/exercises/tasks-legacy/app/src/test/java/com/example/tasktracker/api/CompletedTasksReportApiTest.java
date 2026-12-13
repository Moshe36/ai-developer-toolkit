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

class CompletedTasksReportApiTest extends AbstractApiTest {

    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private void seed(TaskStatus status, String completedAt, Long assigneeId) {
        Task task = new Task();
        task.setTitle("t");
        task.setStatus(status);
        task.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        task.setCompletedAt(completedAt == null ? null : Instant.parse(completedAt));
        if (assigneeId != null) {
            task.setAssignee(members.findById(assigneeId).orElseThrow());
        }
        tasks.save(task);
    }

    @Test
    void emptyRangeListsEveryDayWithZero() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-03").andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value("2026-03-01"))
                .andExpect(jsonPath("$.end").value("2026-03-03"))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.days.length()").value(3))
                .andExpect(jsonPath("$.days[0].date").value("2026-03-01"))
                .andExpect(jsonPath("$.days[0].completed").value(0))
                .andExpect(jsonPath("$.days[2].date").value("2026-03-03"))
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void tasksAreCountedPerUtcDayOfCompletion() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        seed(TaskStatus.DONE, "2026-03-01T00:00:00Z", ada);
        seed(TaskStatus.DONE, "2026-03-01T23:59:59.999Z", null);
        seed(TaskStatus.DONE, "2026-03-03T12:00:00Z", ada);
        seed(TaskStatus.DONE, "2026-02-28T23:59:59.999Z", ada);
        seed(TaskStatus.DONE, "2026-03-04T00:00:00Z", ada);

        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-03").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.days[0].completed").value(2))
                .andExpect(jsonPath("$.days[1].completed").value(0))
                .andExpect(jsonPath("$.days[2].completed").value(1));
    }

    @Test
    void doneTasksWithoutCompletionTimeAreNotCounted() throws Exception {
        seed(TaskStatus.DONE, null, null);
        seed(TaskStatus.DONE, "2026-03-02T10:00:00Z", null);

        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-03").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.days[1].completed").value(1));
    }

    @Test
    void reopenedTasksAreNotCounted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long task = createTask("finish me");
        putJson("/tasks/" + task + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + task + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());

        getJson("/reports/completed-tasks?start=2026-12-03&end=2026-12-03").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.days[0].completed").value(1));

        postJson("/tasks/" + task + "/reopen", "").andExpect(status().isOk());

        getJson("/reports/completed-tasks?start=2026-12-03&end=2026-12-03").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.days[0].completed").value(0));
    }

    @Test
    void memberFilterLimitsTheReportToTheirTasks() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        seed(TaskStatus.DONE, "2026-03-01T10:00:00Z", ada);
        seed(TaskStatus.DONE, "2026-03-01T11:00:00Z", bob);
        seed(TaskStatus.DONE, "2026-03-01T12:00:00Z", null);

        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-01&assigneeId=" + ada)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.days[0].completed").value(1));
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-01").andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void memberWithoutTasksGivesZeros() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        seed(TaskStatus.DONE, "2026-03-01T10:00:00Z", null);

        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-02&assigneeId=" + ada)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.days.length()").value(2));
    }

    @Test
    void rangeOfNinetyDaysIsAcceptedAndNinetyOneIsNot() throws Exception {
        getJson("/reports/completed-tasks?start=2026-01-01&end=2026-03-31").andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(90));
        getJson("/reports/completed-tasks?start=2026-01-01&end=2026-04-01").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "end"));
    }

    @Test
    void endBeforeStartIsRejectedAndSingleDayIsAccepted() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-02&end=2026-03-01").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "end"));
        getJson("/reports/completed-tasks?start=2026-03-02&end=2026-03-02").andExpect(status().isOk())
                .andExpect(jsonPath("$.days.length()").value(1));
    }

    @Test
    void missingOrMalformedDatesAreRejected() throws Exception {
        getJson("/reports/completed-tasks?end=2026-03-01").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "start"));
        getJson("/reports/completed-tasks?start=2026-03-01").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "end"));
        getJson("/reports/completed-tasks").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "start"));
        getJson("/reports/completed-tasks?start=yesterday&end=2026-03-01").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "start"));
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-02-30").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "end"));
    }

    @Test
    void nonNumericAssigneeIsRejected() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-02&assigneeId=abc")
                .andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "assigneeId"));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        getJson("/reports/completed-tasks?start=2026-03-01&end=2026-03-02&assigneeId=999")
                .andExpect(status().isNotFound()).andExpect(error("NOT_FOUND", "assigneeId"));
    }
}
