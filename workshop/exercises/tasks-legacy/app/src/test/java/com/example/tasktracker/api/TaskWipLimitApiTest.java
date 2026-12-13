package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TaskWipLimitApiTest extends AbstractApiTest {

    private long assignedTask(long memberId, String title) throws Exception {
        long taskId = createTask(title);
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        return taskId;
    }

    private void move(long taskId, String status) throws Exception {
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"" + status + "\"}").andExpect(status().isOk());
    }

    private void fillLimit(long memberId) throws Exception {
        for (int i = 0; i < 5; i++) {
            move(assignedTask(memberId, "Busy " + i), "IN_PROGRESS");
        }
    }

    @Test
    void sixthInProgressTaskIsRefused() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        fillLimit(ada);
        long sixth = assignedTask(ada, "Sixth");
        putJson("/tasks/" + sixth + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null))
                .andExpect(jsonPath("$.message").value("Member " + ada + " already has 5 tasks in progress."));
        getJson("/tasks/" + sixth).andExpect(jsonPath("$.status").value("TODO"));
    }

    @Test
    void limitIsPerMember() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        fillLimit(ada);
        move(assignedTask(bob, "Bob's"), "IN_PROGRESS");
    }

    @Test
    void doneAndTodoFreeCapacity() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long first = assignedTask(ada, "First");
        move(first, "IN_PROGRESS");
        long second = assignedTask(ada, "Second");
        move(second, "IN_PROGRESS");
        for (int i = 0; i < 3; i++) {
            move(assignedTask(ada, "Busy " + i), "IN_PROGRESS");
        }
        long sixth = assignedTask(ada, "Sixth");
        putJson("/tasks/" + sixth + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isConflict());
        move(first, "DONE");
        move(sixth, "IN_PROGRESS");
        long seventh = assignedTask(ada, "Seventh");
        putJson("/tasks/" + seventh + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isConflict());
        move(second, "TODO");
        move(seventh, "IN_PROGRESS");
    }

    @Test
    void otherStatusesDoNotCount() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        for (int i = 0; i < 4; i++) {
            move(assignedTask(ada, "Busy " + i), "IN_PROGRESS");
        }
        for (int i = 0; i < 3; i++) {
            move(assignedTask(ada, "Done " + i), "DONE");
            assignedTask(ada, "Todo " + i);
        }
        move(assignedTask(ada, "Fifth"), "IN_PROGRESS");
    }

    @Test
    void unassignedTaskStillReportsMissingAssignee() throws Exception {
        long taskId = createTask("Loose");
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_ASSIGNED", null));
    }

    @Test
    void repeatingInProgressOnTaskAtTheLimitIsAccepted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long first = assignedTask(ada, "First");
        move(first, "IN_PROGRESS");
        for (int i = 0; i < 4; i++) {
            move(assignedTask(ada, "Busy " + i), "IN_PROGRESS");
        }
        move(first, "IN_PROGRESS");
    }

    @Test
    void reassigningInProgressTaskToMemberAtTheLimitIsRefused() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        fillLimit(ada);
        long bobs = assignedTask(bob, "Bob's");
        move(bobs, "IN_PROGRESS");
        putJson("/tasks/" + bobs + "/assignee", "{\"memberId\":" + ada + "}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null));
        getJson("/tasks/" + bobs).andExpect(jsonPath("$.assignee.name").value("Bob"));
    }

    @Test
    void reassigningTodoTaskToMemberAtTheLimitIsAccepted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        fillLimit(ada);
        long bobs = assignedTask(bob, "Bob's");
        putJson("/tasks/" + bobs + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
    }

    @Test
    void reassigningInProgressTaskToMemberBelowTheLimitIsAccepted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        long adas = assignedTask(ada, "Ada's");
        move(adas, "IN_PROGRESS");
        putJson("/tasks/" + adas + "/assignee", "{\"memberId\":" + bob + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value("Bob"));
        putJson("/tasks/" + adas + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
    }

    @Test
    void assigningInProgressTaskToItsOwnerAtTheLimitIsAccepted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long first = assignedTask(ada, "First");
        move(first, "IN_PROGRESS");
        for (int i = 0; i < 4; i++) {
            move(assignedTask(ada, "Busy " + i), "IN_PROGRESS");
        }
        putJson("/tasks/" + first + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
    }
}