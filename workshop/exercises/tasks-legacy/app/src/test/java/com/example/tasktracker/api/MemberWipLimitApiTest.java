package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class MemberWipLimitApiTest extends AbstractApiTest {

    private long assignedTask(long memberId, String title) throws Exception {
        long taskId = createTask(title);
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        return taskId;
    }

    private void toInProgress(long taskId) throws Exception {
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
    }

    @Test
    void newMembersHaveTheDefaultLimitInEveryMemberResponse() throws Exception {
        postJson("/members", "{\"name\":\"Ada\",\"email\":\"ada@example.com\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.wipLimit").value(5));
        long id = createMember("Bob", "bob@example.com");
        getJson("/members").andExpect(jsonPath("$[0].wipLimit").value(5)).andExpect(jsonPath("$[1].wipLimit").value(5));
        getJson("/members/" + id).andExpect(jsonPath("$.wipLimit").value(5));
        long taskId = assignedTask(id, "Docs");
        getJson("/tasks/" + taskId).andExpect(jsonPath("$.assignee.wipLimit").value(5));
    }

    @Test
    void changesTheLimitAndKeepsTheOtherFields() throws Exception {
        long id = createMember("Ada", "ada@example.com");
        putJson("/members/" + id + "/wip-limit", "{\"wipLimit\":3}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.wipLimit").value(3));
        getJson("/members/" + id).andExpect(jsonPath("$.wipLimit").value(3));
        putJson("/members/" + id + "/wip-limit", "{\"wipLimit\":1}").andExpect(status().isOk());
        putJson("/members/" + id + "/wip-limit", "{\"wipLimit\":20}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipLimit").value(20));
    }

    @Test
    void limitSurvivesNameAndEmailChanges() throws Exception {
        long id = createMember("Ada", "ada@example.com");
        putJson("/members/" + id + "/wip-limit", "{\"wipLimit\":7}").andExpect(status().isOk());
        putJson("/members/" + id + "/name", "{\"name\":\"Ada King\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipLimit").value(7));
        putJson("/members/" + id + "/email", "{\"email\":\"ada@new.example.com\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipLimit").value(7));
    }

    @Test
    void invalidLimitsAreValidationFailedOnWipLimit() throws Exception {
        long id = createMember("Ada", "ada@example.com");
        for (String body : new String[] {"{}", "{\"wipLimit\":null}", "{\"wipLimit\":0}", "{\"wipLimit\":21}",
                "{\"wipLimit\":-1}", "{\"wipLimit\":2.5}", "{\"wipLimit\":\"3\"}", "{\"wipLimit\":\"abc\"}",
                "{\"wipLimit\":true}", "{\"wipLimit\":99999999999999}"}) {
            putJson("/members/" + id + "/wip-limit", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(error("VALIDATION_FAILED", "wipLimit"));
        }
        getJson("/members/" + id).andExpect(jsonPath("$.wipLimit").value(5));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        long id = createMember("Ada", "ada@example.com");
        mvc.perform(put("/members/" + id + "/wip-limit").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }

    @Test
    void unknownMemberIsNotFoundAndBadIdIsInvalidParameter() throws Exception {
        putJson("/members/9999/wip-limit", "{\"wipLimit\":3}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        putJson("/members/abc/wip-limit", "{\"wipLimit\":3}")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }

    @Test
    void ownLimitGovernsEnteringInProgress() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        putJson("/members/" + ada + "/wip-limit", "{\"wipLimit\":2}").andExpect(status().isOk());
        toInProgress(assignedTask(ada, "A1"));
        toInProgress(assignedTask(ada, "A2"));
        long third = assignedTask(ada, "A3");
        putJson("/tasks/" + third + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null))
                .andExpect(jsonPath("$.message").value("Member " + ada + " already has 2 tasks in progress."));
        for (int i = 0; i < 5; i++) {
            toInProgress(assignedTask(bob, "B" + i));
        }
        long sixth = assignedTask(bob, "B5");
        putJson("/tasks/" + sixth + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null));
        putJson("/members/" + bob + "/wip-limit", "{\"wipLimit\":6}").andExpect(status().isOk());
        toInProgress(sixth);
    }

    @Test
    void ownLimitGovernsReassigningInProgressTasks() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        putJson("/members/" + bob + "/wip-limit", "{\"wipLimit\":1}").andExpect(status().isOk());
        toInProgress(assignedTask(bob, "Bobs"));
        long adas = assignedTask(ada, "Adas");
        toInProgress(adas);
        putJson("/tasks/" + adas + "/assignee", "{\"memberId\":" + bob + "}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null));
        getJson("/tasks/" + adas).andExpect(jsonPath("$.assignee.id").value(ada));
    }

    @Test
    void loweringBelowCurrentInProgressMovesNothingButBlocksMore() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long first = assignedTask(ada, "A1");
        long second = assignedTask(ada, "A2");
        long third = assignedTask(ada, "A3");
        toInProgress(first);
        toInProgress(second);
        toInProgress(third);
        long fourth = assignedTask(ada, "A4");
        putJson("/members/" + ada + "/wip-limit", "{\"wipLimit\":1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wipLimit").value(1));
        getJson("/tasks?status=IN_PROGRESS").andExpect(jsonPath("$.length()").value(3));
        putJson("/tasks/" + fourth + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("WIP_LIMIT_REACHED", null));
        putJson("/tasks/" + first + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        putJson("/tasks/" + second + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        putJson("/tasks/" + fourth + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict());
        putJson("/tasks/" + third + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        toInProgress(fourth);
    }
}