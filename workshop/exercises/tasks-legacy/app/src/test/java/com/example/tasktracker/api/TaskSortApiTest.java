package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class TaskSortApiTest extends AbstractApiTest {

    private long createWithDue(String title, String dueDate) throws Exception {
        String due = dueDate == null ? "" : ",\"dueDate\":\"" + dueDate + "\"";
        String body = postJson("/tasks", "{\"title\":\"" + title + "\"" + due + "}").andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();
    }

    private void setPriority(long id, String priority) throws Exception {
        putJson("/tasks/" + id + "/priority", "{\"priority\":\"" + priority + "\"}").andExpect(status().isOk());
    }

    @Test
    void defaultOrderIsCreationOldestFirstAndDescReverses() throws Exception {
        createTask("first");
        createTask("second");
        createTask("third");

        getJson("/tasks").andExpect(jsonPath("$[0].title").value("first"))
                .andExpect(jsonPath("$[2].title").value("third"));
        getJson("/tasks?sort=createdAt").andExpect(jsonPath("$[0].title").value("first"));
        // the test clock is frozen, so all three share one createdAt; descending reverses the order, newest id first
        getJson("/tasks?sort=createdAt&direction=desc").andExpect(jsonPath("$[0].title").value("third"))
                .andExpect(jsonPath("$[2].title").value("first"));
        getJson("/tasks?direction=desc").andExpect(jsonPath("$[0].title").value("third"));
    }

    @Test
    void dueDateSortPutsTasksWithoutDueDateLastInBothDirections() throws Exception {
        createWithDue("none", null);
        createWithDue("late", "2026-12-30T10:00:00Z");
        createWithDue("early", "2026-12-10T10:00:00Z");
        createWithDue("early-too", "2026-12-10T10:00:00Z");

        getJson("/tasks?sort=dueDate").andExpect(jsonPath("$[0].title").value("early"))
                .andExpect(jsonPath("$[1].title").value("early-too"))
                .andExpect(jsonPath("$[2].title").value("late"))
                .andExpect(jsonPath("$[3].title").value("none"));
        getJson("/tasks?sort=DUEDATE&direction=DESC").andExpect(jsonPath("$[0].title").value("late"))
                .andExpect(jsonPath("$[1].title").value("early"))
                .andExpect(jsonPath("$[2].title").value("early-too"))
                .andExpect(jsonPath("$[3].title").value("none"));
    }

    @Test
    void prioritySortBreaksTiesByCreationTimeOldestFirst() throws Exception {
        long a = createTask("a-medium");
        long b = createTask("b-high");
        long c = createTask("c-low");
        long d = createTask("d-high");
        setPriority(b, "HIGH");
        setPriority(c, "LOW");
        setPriority(d, "HIGH");

        getJson("/tasks?sort=priority").andExpect(jsonPath("$[0].title").value("c-low"))
                .andExpect(jsonPath("$[1].title").value("a-medium"))
                .andExpect(jsonPath("$[2].title").value("b-high"))
                .andExpect(jsonPath("$[3].title").value("d-high"));
        getJson("/tasks?sort=priority&direction=desc").andExpect(jsonPath("$[0].title").value("b-high"))
                .andExpect(jsonPath("$[1].title").value("d-high"))
                .andExpect(jsonPath("$[2].title").value("a-medium"))
                .andExpect(jsonPath("$[3].title").value("c-low"));
    }

    @Test
    void sortingIsAppliedAfterFilters() throws Exception {
        long x = createTask("x");
        long y = createTask("y");
        createTask("z");
        setPriority(x, "HIGH");
        setPriority(y, "HIGH");

        getJson("/tasks?priority=HIGH&sort=createdAt&direction=desc").andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("y")).andExpect(jsonPath("$[1].title").value("x"));
    }

    @Test
    void unknownSortOrDirectionIsInvalidParameter() throws Exception {
        getJson("/tasks?sort=title").andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "sort"));
        getJson("/tasks?sort=").andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "sort"));
        getJson("/tasks?direction=up").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "direction"));
        getJson("/tasks?sort=dueDate&direction=").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "direction"));
    }
}
