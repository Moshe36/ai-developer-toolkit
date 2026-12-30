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

class MemberWorkloadApiTest extends AbstractApiTest {

    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private void seed(TaskStatus status, Long assigneeId) {
        Task task = new Task();
        task.setTitle("t");
        task.setStatus(status);
        task.setCreatedAt(Instant.parse("2026-12-01T00:00:00Z"));
        if (assigneeId != null) {
            task.setAssignee(members.findById(assigneeId).orElseThrow());
        }
        tasks.save(task);
    }

    @Test
    void noMembersGiveEmptyArray() throws Exception {
        getJson("/reports/member-workload").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void membersWithoutTasksAppearWithZeros() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        createTask("unowned");
        getJson("/reports/member-workload").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(ada))
                .andExpect(jsonPath("$[0].name").value("Ada"))
                .andExpect(jsonPath("$[0].open").value(0))
                .andExpect(jsonPath("$[0].done").value(0))
                .andExpect(jsonPath("$[0].length()").value(4));
    }

    @Test
    void countsOpenAndDonePerMemberOrderedByOpenThenName() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("bob", "bob@example.com");
        long cy = createMember("Cy", "cy@example.com");
        seed(TaskStatus.TODO, bob);
        seed(TaskStatus.IN_PROGRESS, bob);
        seed(TaskStatus.DONE, bob);
        seed(TaskStatus.TODO, ada);
        seed(TaskStatus.TODO, null);

        getJson("/reports/member-workload").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].memberId").value(bob))
                .andExpect(jsonPath("$[0].open").value(2))
                .andExpect(jsonPath("$[0].done").value(1))
                .andExpect(jsonPath("$[1].memberId").value(ada))
                .andExpect(jsonPath("$[1].open").value(1))
                .andExpect(jsonPath("$[1].done").value(0))
                .andExpect(jsonPath("$[2].memberId").value(cy))
                .andExpect(jsonPath("$[2].open").value(0))
                .andExpect(jsonPath("$[2].done").value(0));
    }

    @Test
    void equalOpenCountsAreOrderedByNameIgnoringCaseThenId() throws Exception {
        long zed = createMember("zed", "zed@example.com");
        long bea = createMember("Bea", "bea@example.com");
        long bea2 = createMember("bea", "bea2@example.com");
        long amy = createMember("Amy", "amy@example.com");

        getJson("/reports/member-workload").andExpect(status().isOk())
                .andExpect(jsonPath("$[0].memberId").value(amy))
                .andExpect(jsonPath("$[1].memberId").value(bea))
                .andExpect(jsonPath("$[2].memberId").value(bea2))
                .andExpect(jsonPath("$[3].memberId").value(zed));
    }

    @Test
    void reportReflectsCurrentData() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        getJson("/reports/member-workload").andExpect(jsonPath("$[0].open").value(0));
        long task = createTask("one");
        putJson("/tasks/" + task + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        getJson("/reports/member-workload").andExpect(jsonPath("$[0].open").value(1))
                .andExpect(jsonPath("$[0].done").value(0));
        putJson("/tasks/" + task + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        getJson("/reports/member-workload").andExpect(jsonPath("$[0].open").value(0))
                .andExpect(jsonPath("$[0].done").value(1));
    }
}