package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TaskPriorityFilterApiTest extends AbstractApiTest {

    @Test
    void filtersByPriorityAndCombinesWithOtherFilters() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long high = createTask("Urgent");
        long low = createTask("Later");
        createTask("Normal");
        putJson("/tasks/" + high + "/priority", "{\"priority\":\"HIGH\"}").andExpect(status().isOk());
        putJson("/tasks/" + low + "/priority", "{\"priority\":\"LOW\"}").andExpect(status().isOk());
        putJson("/tasks/" + high + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());

        getJson("/tasks?priority=HIGH").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].title").value("Urgent"));
        getJson("/tasks?priority=MEDIUM").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Normal"));
        getJson("/tasks?priority=HIGH&assigneeId=" + ada).andExpect(jsonPath("$.length()").value(1));
        getJson("/tasks?priority=LOW&assigneeId=" + ada).andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks?priority=HIGH&unassigned=true").andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks?priority=LOW&unassigned=true&status=TODO").andExpect(jsonPath("$.length()").value(1));
        getJson("/tasks?priority=HIGH&status=DONE").andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks?priority=HIGH&overdue=true").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unknownPriorityIsInvalidParameter() throws Exception {
        getJson("/tasks?priority=URGENT").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "priority"));
    }
}
