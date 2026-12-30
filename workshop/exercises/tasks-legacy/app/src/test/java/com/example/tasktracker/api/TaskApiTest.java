package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

class TaskApiTest extends AbstractApiTest {

    @Test
    void createsTaskAsTodoWithoutAssignee() throws Exception {
        postJson("/tasks", "{\"title\":\"Write docs\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("Write docs"))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee").value(Matchers.nullValue()))
                .andExpect(jsonPath("$.createdAt").value("2026-12-03T08:51:59.450Z"));
    }

    @Test
    void rejectsBlankTitle() throws Exception {
        postJson("/tasks", "{\"title\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "title"))
                .andExpect(jsonPath("$.message").value("Field 'title' must not be blank."));
    }

    @Test
    void listsAndFetchesTasks() throws Exception {
        long id = createTask("One");
        createTask("Two");
        getJson("/tasks").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        getJson("/tasks/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("One"));
    }

    @Test
    void filtersTasksByStatus() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long open = createTask("Open");
        long started = createTask("Started");
        putJson("/tasks/" + started + "/assignee", "{\"memberId\":" + memberId + "}").andExpect(status().isOk());
        putJson("/tasks/" + started + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        getJson("/tasks?status=TODO").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(open))
                .andExpect(jsonPath("$[0].status").value("TODO"))
                .andExpect(jsonPath("$[0].assignee").value(Matchers.nullValue()));
        getJson("/tasks?status=IN_PROGRESS").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(started))
                .andExpect(jsonPath("$[0].assignee.id").value(memberId));
        getJson("/tasks?status=DONE").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void unknownStatusFilterIsInvalidParameter() throws Exception {
        getJson("/tasks?status=BOGUS").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "status"));
    }

    @Test
    void statusFilterIsCaseSensitive() throws Exception {
        createTask("Open");
        getJson("/tasks?status=todo").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "status"));
    }

    @Test
    void emptyStatusFilterReturnsAllTasks() throws Exception {
        createTask("Open");
        getJson("/tasks?status=").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        getJson("/tasks/12345").andExpect(status().isNotFound()).andExpect(error("NOT_FOUND", null));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        getJson("/tasks/abc").andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "id"));
    }

    @Test
    void cannotStartTaskWithoutAssignee() throws Exception {
        long id = createTask("Work");
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_ASSIGNED", null));
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_NOT_ASSIGNED", null));
    }

    @Test
    void assignedTaskGoesThroughLifecycleAndThenIsFrozen() throws Exception {
        long memberId = createMember("Ada", "ada@example.com");
        long id = createTask("Work");
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + memberId + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.id").value(memberId))
                .andExpect(jsonPath("$.assignee.email").value("ada@example.com"));
        putJson("/tasks/" + id + "/status", "{\"status\":\"IN_PROGRESS\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        putJson("/tasks/" + id + "/status", "{\"status\":\"DONE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        putJson("/tasks/" + id + "/status", "{\"status\":\"TODO\"}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + memberId + "}")
                .andExpect(status().isConflict())
                .andExpect(error("TASK_ALREADY_DONE", null));
    }

    @Test
    void statusValidation() throws Exception {
        long id = createTask("Work");
        putJson("/tasks/" + id + "/status", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "status"));
        putJson("/tasks/" + id + "/status", "{\"status\":\"BOGUS\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
        putJson("/tasks/9999/status", "{\"status\":\"TODO\"}")
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", null));
    }

    @Test
    void assignmentValidation() throws Exception {
        long id = createTask("Work");
        putJson("/tasks/" + id + "/assignee", "{}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "memberId"));
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":777}")
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "memberId"));
        putJson("/tasks/9999/assignee", "{\"memberId\":1}")
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", null));
    }

    @Test
    void assigneeCanBeReplaced() throws Exception {
        long first = createMember("Ada", "ada@example.com");
        long second = createMember("Bob", "bob@example.com");
        long id = createTask("Work");
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + first + "}").andExpect(status().isOk());
        putJson("/tasks/" + id + "/assignee", "{\"memberId\":" + second + "}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.id").value(second));
    }

    @Test
    void filtersTasksByAssignee() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        long adas = createTask("Adas");
        long bobs = createTask("Bobs");
        createTask("Unassigned");
        putJson("/tasks/" + adas + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + bobs + "/assignee", "{\"memberId\":" + bob + "}").andExpect(status().isOk());
        getJson("/tasks?assigneeId=" + ada).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(adas))
                .andExpect(jsonPath("$[0].assignee.id").value(ada));
        getJson("/tasks?assigneeId=").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void combinesAssigneeAndStatusFilters() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long started = createTask("Started");
        long open = createTask("Open");
        putJson("/tasks/" + started + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + open + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + started + "/status", "{\"status\":\"IN_PROGRESS\"}").andExpect(status().isOk());
        getJson("/tasks?assigneeId=" + ada + "&status=IN_PROGRESS").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(started));
        getJson("/tasks?assigneeId=" + ada + "&status=DONE").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void memberWithoutTasksGivesEmptyList() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        createTask("Nobody's");
        getJson("/tasks?assigneeId=" + ada).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unknownAssigneeFilterIsNotFound() throws Exception {
        getJson("/tasks?assigneeId=777").andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "assigneeId"));
    }

    @Test
    void nonNumericAssigneeFilterIsInvalidParameter() throws Exception {
        getJson("/tasks?assigneeId=abc").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "assigneeId"));
    }

    @Test
    void unassignedFilterReturnsOnlyTasksWithoutAssignee() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long owned = createTask("Owned");
        long free = createTask("Free");
        putJson("/tasks/" + owned + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        getJson("/tasks?unassigned=true").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(free))
                .andExpect(jsonPath("$[0].assignee").value(Matchers.nullValue()));
    }

    @Test
    void unassignedFalseIsSameAsOmitted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long owned = createTask("Owned");
        createTask("Free");
        putJson("/tasks/" + owned + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        getJson("/tasks?unassigned=false").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void unassignedCombinesWithStatus() throws Exception {
        long free = createTask("Free");
        getJson("/tasks?unassigned=true&status=TODO").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(free));
        getJson("/tasks?unassigned=true&status=DONE").andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unassignedWithAssigneeIdIsInvalidParameter() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        getJson("/tasks?unassigned=true&assigneeId=" + ada).andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "unassigned"));
        getJson("/tasks?unassigned=true&assigneeId=777").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "unassigned"));
    }

    @Test
    void unassignedFalseWithAssigneeIdIsAllowed() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        getJson("/tasks?unassigned=false&assigneeId=" + ada).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nonBooleanUnassignedIsInvalidParameter() throws Exception {
        getJson("/tasks?unassigned=maybe").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "unassigned"));
    }}
