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

class OverdueByMemberApiTest extends AbstractApiTest {

    private static final Instant LATE = Instant.parse("2026-12-02T23:59:59Z");
    private static final Instant START_OF_TODAY = Instant.parse("2026-12-03T00:00:00Z");

    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private void seed(TaskStatus status, Long assigneeId, Instant dueDate) {
        Task task = new Task();
        task.setTitle("t");
        task.setStatus(status);
        task.setDueDate(dueDate);
        task.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        if (assigneeId != null) {
            task.setAssignee(members.findById(assigneeId).orElseThrow());
        }
        tasks.save(task);
    }

    @Test
    void noMembersGiveEmptyListAndZeroUnassigned() throws Exception {
        getJson("/reports/overdue-by-member").andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(0))
                .andExpect(jsonPath("$.unassignedOverdue").value(0))
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void membersWithoutOverdueTasksAppearWithZero() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        seed(TaskStatus.TODO, ada, START_OF_TODAY);
        seed(TaskStatus.TODO, ada, null);
        getJson("/reports/overdue-by-member").andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(1))
                .andExpect(jsonPath("$.members[0].memberId").value(ada))
                .andExpect(jsonPath("$.members[0].name").value("Ada"))
                .andExpect(jsonPath("$.members[0].overdue").value(0))
                .andExpect(jsonPath("$.members[0].length()").value(3));
    }

    @Test
    void countsOverdueTasksOrderedByCountThenNameThenId() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("bob", "bob@example.com");
        long cy = createMember("Cy", "cy@example.com");
        seed(TaskStatus.TODO, bob, LATE);
        seed(TaskStatus.IN_PROGRESS, bob, LATE);
        seed(TaskStatus.DONE, bob, LATE);
        seed(TaskStatus.TODO, ada, LATE);
        seed(TaskStatus.TODO, null, LATE);
        seed(TaskStatus.TODO, null, LATE);
        seed(TaskStatus.DONE, null, LATE);

        getJson("/reports/overdue-by-member").andExpect(status().isOk())
                .andExpect(jsonPath("$.members.length()").value(3))
                .andExpect(jsonPath("$.members[0].memberId").value(bob))
                .andExpect(jsonPath("$.members[0].overdue").value(2))
                .andExpect(jsonPath("$.members[1].memberId").value(ada))
                .andExpect(jsonPath("$.members[1].overdue").value(1))
                .andExpect(jsonPath("$.members[2].memberId").value(cy))
                .andExpect(jsonPath("$.members[2].overdue").value(0))
                .andExpect(jsonPath("$.unassignedOverdue").value(2));
    }

    @Test
    void equalCountsAreOrderedByNameIgnoringCaseThenId() throws Exception {
        long zed = createMember("zed", "zed@example.com");
        long bea = createMember("Bea", "bea@example.com");
        long bea2 = createMember("bea", "bea2@example.com");
        long amy = createMember("Amy", "amy@example.com");

        getJson("/reports/overdue-by-member").andExpect(status().isOk())
                .andExpect(jsonPath("$.members[0].memberId").value(amy))
                .andExpect(jsonPath("$.members[1].memberId").value(bea))
                .andExpect(jsonPath("$.members[2].memberId").value(bea2))
                .andExpect(jsonPath("$.members[3].memberId").value(zed));
    }

    @Test
    void reportAgreesWithTheOverdueTaskListAndReflectsCurrentData() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        seed(TaskStatus.TODO, ada, LATE);
        getJson("/tasks?overdue=true&assigneeId=" + ada).andExpect(jsonPath("$.length()").value(1));
        getJson("/reports/overdue-by-member").andExpect(jsonPath("$.members[0].overdue").value(1));
        long taskId = tasks.findAll().get(0).getId();
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        getJson("/reports/overdue-by-member").andExpect(jsonPath("$.members[0].overdue").value(0));
    }
}
