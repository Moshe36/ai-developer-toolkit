package com.example.tasktracker;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class TaskTrackerApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void createsMemberAndTaskThenAssignsAndCompletesIt() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1));

        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Write docs\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assignee").doesNotExist());

        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee.name").value("Ada"));

        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mvc.perform(get("/tasks/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Write docs"));
        mvc.perform(get("/tasks")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/members")).andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void sortsTasks() throws Exception {
        String future = Instant.now().plus(10, ChronoUnit.DAYS).toString();
        String sooner = Instant.now().plus(5, ChronoUnit.DAYS).toString();
        String[] bodies = {
            "{\"title\":\"A\",\"priority\":\"HIGH\"}",
            "{\"title\":\"B\",\"priority\":\"LOW\",\"dueDate\":\"" + future + "\"}",
            "{\"title\":\"C\",\"priority\":\"HIGH\",\"dueDate\":\"" + sooner + "\"}"};
        for (String b : bodies) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content(b));
        }
        mvc.perform(get("/tasks")).andExpect(jsonPath("$[0].title").value("A"));
        mvc.perform(get("/tasks?direction=desc")).andExpect(jsonPath("$[0].title").value("C"));
        mvc.perform(get("/tasks?sort=dueDate"))
                .andExpect(jsonPath("$[0].title").value("C"))
                .andExpect(jsonPath("$[2].title").value("A"));
        mvc.perform(get("/tasks?sort=dueDate&direction=desc"))
                .andExpect(jsonPath("$[0].title").value("B"))
                .andExpect(jsonPath("$[2].title").value("A"));
        mvc.perform(get("/tasks?sort=priority&direction=desc"))
                .andExpect(jsonPath("$[0].title").value("A"))
                .andExpect(jsonPath("$[1].title").value("C"))
                .andExpect(jsonPath("$[2].title").value("B"));
        mvc.perform(get("/tasks?sort=bogus"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
        mvc.perform(get("/tasks?direction=up"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void getsSingleMember() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));

        mvc.perform(get("/members/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        mvc.perform(get("/members/99")).andExpect(status().isNotFound());
        mvc.perform(get("/members/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void changesMemberEmail() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob\",\"email\":\"bob@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));

        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ada@new.example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@new.example.com"))
                .andExpect(jsonPath("$.name").value("Ada"));
        mvc.perform(get("/tasks/1"))
                .andExpect(jsonPath("$.assignee.email").value("ada@new.example.com"))
                .andExpect(jsonPath("$.status").value("TODO"));

        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"ADA@New.Example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ADA@New.Example.com"));

        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"BOB@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_TAKEN"));
        mvc.perform(get("/members")).andExpect(jsonPath("$[0].email").value("ADA@New.Example.com"));

        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("email"));
        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"nope\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/members/1/email").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/members/99/email").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@example.com\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void changesMemberName() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));

        mvc.perform(put("/members/1/name").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ada Lovelace\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        mvc.perform(get("/tasks/1")).andExpect(jsonPath("$.assignee.name").value("Ada Lovelace"));

        mvc.perform(put("/members/1/name").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("name"));
        mvc.perform(put("/members/1/name").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/members/99/name").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"X\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void filtersTasksByStatus() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Two\"}"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/2/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));

        mvc.perform(get("/tasks")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/tasks").param("status", "TODO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("One"))
                .andExpect(jsonPath("$[0].status").value("TODO"));
        mvc.perform(get("/tasks").param("status", "DONE"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Two"))
                .andExpect(jsonPath("$[0].assignee.name").value("Ada"));
        mvc.perform(get("/tasks").param("status", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void filtersTasksByAssignee() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob\",\"email\":\"bob@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Two\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/2/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));

        mvc.perform(get("/tasks").param("assigneeId", "1"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/tasks").param("assigneeId", "1").param("status", "DONE"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Two"));
        mvc.perform(get("/tasks").param("assigneeId", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks").param("assigneeId", "99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.field").value("assigneeId"));
    }

    @Test
    void filtersUnassignedTasks() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Two\"}"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));

        mvc.perform(get("/tasks").param("unassigned", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("One"));
        mvc.perform(get("/tasks").param("unassigned", "true").param("status", "TODO"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/tasks").param("unassigned", "true").param("status", "DONE"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks").param("unassigned", "false"))
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/tasks").param("unassigned", "true").param("assigneeId", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("unassigned"));
    }

    @Test
    void unassignsTask() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(delete("/tasks/1/assignee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mvc.perform(delete("/tasks/1/assignee"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignee").doesNotExist());
        mvc.perform(delete("/tasks/99/assignee")).andExpect(status().isNotFound());

        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}"));
        mvc.perform(delete("/tasks/1/assignee"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_IN_PROGRESS"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DONE\"}"));
        mvc.perform(delete("/tasks/1/assignee"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_ALREADY_DONE"));
    }

    @Test
    void renamesTask() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Typo\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}"));

        mvc.perform(put("/tasks/1/title").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Fixed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Fixed"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.assignee.name").value("Ada"));
        mvc.perform(get("/tasks/1")).andExpect(jsonPath("$.title").value("Fixed"));

        mvc.perform(put("/tasks/1/title").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("title"));
        mvc.perform(put("/tasks/1/title").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/tasks/1")).andExpect(jsonPath("$.title").value("Fixed"));

        mvc.perform(put("/tasks/99/title").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"X\"}"))
                .andExpect(status().isNotFound());

        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));
        mvc.perform(put("/tasks/1/title").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Again\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_ALREADY_DONE"));
        mvc.perform(get("/tasks/1")).andExpect(jsonPath("$.title").value("Fixed"));
    }

    @Test
    void rejectsUnknownStatusFilter() throws Exception {
        mvc.perform(get("/tasks").param("status", "BOGUS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("status"));
    }

    @Test
    void returnsErrorEnvelopeForInvalidRequest() throws Exception {
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.field").value("title"));
    }

    @Test
    void managesTaskDescription() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"One\",\"description\":\"Details\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.description").value("Details"));
        mvc.perform(put("/tasks/1/description").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").doesNotExist());
        mvc.perform(put("/tasks/1/description").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"" + "x".repeat(2001) + "\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/tasks/1/description").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"" + "x".repeat(2000) + "\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));
        mvc.perform(put("/tasks/1/description").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\":\"new\"}"))
                .andExpect(status().isConflict());
    }
    @Test
    void managesTaskDueDate() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"One\",\"dueDate\":\"2000-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("dueDate"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"One\",\"dueDate\":\"2999-01-01T00:00:00Z\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dueDate").value("2999-01-01T00:00:00Z"));
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dueDate\":\"2000-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dueDate\":\"2998-01-01T00:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value("2998-01-01T00:00:00Z"));
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dueDate\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").doesNotExist());
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                .content("{\"dueDate\":\"2999-01-01T00:00:00Z\"}"));
        mvc.perform(delete("/tasks/1/due-date"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").doesNotExist());
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                .content("{\"dueDate\":\"2999-01-01T00:00:00Z\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));
        mvc.perform(put("/tasks/1/due-date").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"dueDate\":\"2998-01-01T00:00:00Z\"}"))
                .andExpect(status().isConflict());
        mvc.perform(delete("/tasks/1/due-date")).andExpect(status().isConflict());
    }

    @Test
    void recordsCompletionTimeWhenTaskIsDone() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());

        Instant before = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completedAt").isNotEmpty());
        Instant after = Instant.now();

        Instant completedAt = taskRepository.findById(1L).orElseThrow().getCompletedAt();
        org.junit.jupiter.api.Assertions.assertFalse(completedAt.isBefore(before));
        org.junit.jupiter.api.Assertions.assertFalse(completedAt.isAfter(after));

        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"TODO\"}"))
                .andExpect(status().isConflict());
        mvc.perform(get("/tasks/1"))
                .andExpect(jsonPath("$.completedAt").value(completedAt.toString()));
        org.junit.jupiter.api.Assertions.assertEquals(completedAt,
                taskRepository.findById(1L).orElseThrow().getCompletedAt());
    }

    @Test
    void reopensDoneTask() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"One\"}"));
        mvc.perform(post("/tasks/1/reopen")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_NOT_DONE"));
        mvc.perform(post("/tasks/99/reopen")).andExpect(status().isNotFound());
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));
        mvc.perform(post("/tasks/1/reopen"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.completedAt").doesNotExist())
                .andExpect(jsonPath("$.assignee.id").value(1))
                .andExpect(jsonPath("$.title").value("One"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
        mvc.perform(post("/tasks/1/reopen")).andExpect(status().isConflict());
    }

    @Test
    void tasksDoneBeforeFeatureHaveNoCompletionTime() throws Exception {
        Task legacy = new Task("Legacy", Instant.now());
        legacy.setStatus(TaskStatus.DONE);
        taskRepository.save(legacy);

        mvc.perform(get("/tasks/" + legacy.getId()))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.completedAt").doesNotExist());
    }

    @Test
    void listsOverdueTasks() throws Exception {
        Instant past = Instant.now().minus(3, ChronoUnit.DAYS);
        Task late = new Task("Late", Instant.now());
        late.setDueDate(past);
        Task lateDone = new Task("Late but done", Instant.now());
        lateDone.setDueDate(past);
        lateDone.setStatus(TaskStatus.DONE);
        Task noDue = new Task("No due date", Instant.now());
        Task future = new Task("Future", Instant.now());
        future.setDueDate(Instant.now().plus(3, ChronoUnit.DAYS));
        taskRepository.saveAll(List.of(late, lateDone, noDue, future));

        mvc.perform(get("/tasks?overdue=true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Late"))
                .andExpect(jsonPath("$[0].overdue").value(true));
        mvc.perform(get("/tasks?overdue=true&status=TODO")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/tasks?overdue=true&status=DONE")).andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks?overdue=true&unassigned=true")).andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/tasks?overdue=false")).andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/tasks")).andExpect(jsonPath("$[?(@.overdue == true)]", hasSize(1)));
        mvc.perform(get("/tasks/" + noDue.getId())).andExpect(jsonPath("$.overdue").value(false));
        mvc.perform(get("/tasks/" + lateDone.getId())).andExpect(jsonPath("$.overdue").value(false));
    }

    @Test
    void reportsTaskCounts() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}")).andExpect(status().isCreated());
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"B\"}"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/2/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}"));

        mvc.perform(get("/reports/task-counts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byStatus.TODO").value(1))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.byStatus.DONE").value(0))
                .andExpect(jsonPath("$.unassigned").value(1))
                .andExpect(jsonPath("$.overdue").value(0));
        mvc.perform(get("/reports/task-counts?assigneeId=1"))
                .andExpect(jsonPath("$.byStatus.TODO").value(0))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.unassigned").value(0));
        mvc.perform(get("/reports/task-counts?assigneeId=99")).andExpect(status().isNotFound());
    }

    @Test
    void reportsMemberWorkload() throws Exception {
        for (String n : List.of("Zed", "Bob", "Ann")) {
            mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"" + n + "\",\"email\":\"" + n + "@example.com\"}"));
        }
        for (String t : List.of("A", "B", "C")) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"" + t + "\"}"));
        }
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"));
        mvc.perform(put("/tasks/3/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/2/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));
        mvc.perform(put("/tasks/3/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}"));

        mvc.perform(get("/reports/member-workload"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].name").value("Bob"))
                .andExpect(jsonPath("$[0].open").value(1))
                .andExpect(jsonPath("$[0].done").value(1))
                .andExpect(jsonPath("$[1].name").value("Zed"))
                .andExpect(jsonPath("$[1].open").value(1))
                .andExpect(jsonPath("$[1].done").value(0))
                .andExpect(jsonPath("$[2].name").value("Ann"))
                .andExpect(jsonPath("$[2].open").value(0));
    }

    @Test
    void reportsOverdueByMember() throws Exception {
        for (String n : List.of("zed", "Bob", "Ann", "Cy")) {
            addMember(n);
        }
        Member zed = memberRepository.findAll().stream().filter(m -> m.getName().equals("zed")).findFirst().get();
        Member bob = memberRepository.findAll().stream().filter(m -> m.getName().equals("Bob")).findFirst().get();
        Member cy = memberRepository.findAll().stream().filter(m -> m.getName().equals("Cy")).findFirst().get();
        Instant past = Instant.now().minus(3, ChronoUnit.DAYS);
        List<Task> all = new java.util.ArrayList<>();
        for (Member owner : java.util.Arrays.asList(zed, zed, bob, bob, cy, null)) {
            Task t = new Task("T", Instant.now());
            t.setDueDate(past);
            t.setAssignee(owner);
            all.add(t);
        }
        Task done = new Task("Done", Instant.now());
        done.setDueDate(past);
        done.setAssignee(cy);
        done.setStatus(TaskStatus.DONE);
        Task future = new Task("Future", Instant.now());
        future.setDueDate(Instant.now().plus(3, ChronoUnit.DAYS));
        future.setAssignee(cy);
        all.add(done);
        all.add(future);
        taskRepository.saveAll(all);

        mvc.perform(get("/reports/overdue-by-member"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unassignedOverdue").value(1))
                .andExpect(jsonPath("$.members", hasSize(4)))
                .andExpect(jsonPath("$.members[0].name").value("Bob"))
                .andExpect(jsonPath("$.members[0].overdue").value(2))
                .andExpect(jsonPath("$.members[1].name").value("zed"))
                .andExpect(jsonPath("$.members[1].overdue").value(2))
                .andExpect(jsonPath("$.members[2].name").value("Cy"))
                .andExpect(jsonPath("$.members[2].overdue").value(1))
                .andExpect(jsonPath("$.members[3].name").value("Ann"))
                .andExpect(jsonPath("$.members[3].overdue").value(0));
    }

    private void json(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder b, String body) throws Exception {
        mvc.perform(b.contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isOk());
    }

    @Test
    void limitsInProgressTasksPerMember() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob\",\"email\":\"bob@example.com\"}"));
        for (int i = 1; i <= 7; i++) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T" + i + "\"}"));
            json(put("/tasks/" + i + "/assignee"), "{\"memberId\":1}");
        }
        for (int i = 1; i <= 5; i++) {
            json(put("/tasks/" + i + "/status"), "{\"status\":\"IN_PROGRESS\"}");
        }
        json(put("/tasks/1/status"), "{\"status\":\"IN_PROGRESS\"}");
        mvc.perform(put("/tasks/6/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WIP_LIMIT_REACHED"));

        json(put("/tasks/1/status"), "{\"status\":\"DONE\"}");
        json(put("/tasks/2/status"), "{\"status\":\"TODO\"}");
        json(put("/tasks/6/status"), "{\"status\":\"IN_PROGRESS\"}");
        json(put("/tasks/7/status"), "{\"status\":\"IN_PROGRESS\"}");

        json(put("/tasks/3/assignee"), "{\"memberId\":1}");
        mvc.perform(put("/tasks/3/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"))
                .andExpect(status().isOk());
        mvc.perform(put("/tasks/4/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"))
                .andExpect(status().isOk());
        for (int i = 8; i <= 12; i++) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"B" + i + "\"}"));
            json(put("/tasks/" + i + "/assignee"), "{\"memberId\":2}");
        }
        json(put("/tasks/8/status"), "{\"status\":\"IN_PROGRESS\"}");
        json(put("/tasks/9/status"), "{\"status\":\"IN_PROGRESS\"}");
        json(put("/tasks/10/status"), "{\"status\":\"IN_PROGRESS\"}");
        json(put("/tasks/11/status"), "{\"status\":\"IN_PROGRESS\"}");
        mvc.perform(put("/tasks/5/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WIP_LIMIT_REACHED"));
        mvc.perform(put("/tasks/2/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"))
                .andExpect(status().isOk());
    }

    private void addMember(String name) throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"email\":\"" + name + "@example.com\"}"));
    }

    private void wip(int memberId, String body, int expected) throws Exception {
        mvc.perform(put("/members/" + memberId + "/wip-limit").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expected));
    }

    @Test
    void membersHaveConfigurableWipLimit() throws Exception {
        addMember("ada");
        mvc.perform(get("/members/1")).andExpect(jsonPath("$.wipLimit").value(5));
        mvc.perform(get("/members")).andExpect(jsonPath("$[0].wipLimit").value(5));
        mvc.perform(put("/members/1/wip-limit").contentType(MediaType.APPLICATION_JSON).content("{\"wipLimit\":20}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.wipLimit").value(20));
        wip(1, "{\"wipLimit\":1}", 200);
        wip(1, "{\"wipLimit\":0}", 400);
        wip(1, "{\"wipLimit\":21}", 400);
        wip(1, "{\"wipLimit\":2.5}", 400);
        wip(1, "{\"wipLimit\":\"3\"}", 400);
        wip(1, "{\"wipLimit\":null}", 400);
        wip(1, "{}", 400);
        wip(9, "{\"wipLimit\":3}", 404);
        mvc.perform(get("/members/1")).andExpect(jsonPath("$.wipLimit").value(1));
    }

    @Test
    void wipRulesUseTheMembersOwnLimit() throws Exception {
        addMember("ada");
        addMember("bob");
        wip(1, "{\"wipLimit\":2}", 200);
        for (int i = 1; i <= 4; i++) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T" + i + "\"}"));
            json(put("/tasks/" + i + "/assignee"), "{\"memberId\":1}");
        }
        json(put("/tasks/1/status"), "{\"status\":\"IN_PROGRESS\"}");
        json(put("/tasks/2/status"), "{\"status\":\"IN_PROGRESS\"}");
        mvc.perform(put("/tasks/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WIP_LIMIT_REACHED"));

        json(put("/tasks/4/assignee"), "{\"memberId\":2}");
        json(put("/tasks/4/status"), "{\"status\":\"IN_PROGRESS\"}");
        wip(2, "{\"wipLimit\":1}", 200);
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("WIP_LIMIT_REACHED"));

        wip(1, "{\"wipLimit\":1}", 200);
        mvc.perform(get("/tasks?assigneeId=1&status=IN_PROGRESS")).andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(put("/tasks/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict());
        json(put("/tasks/1/status"), "{\"status\":\"TODO\"}");
        mvc.perform(put("/tasks/3/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict());
        json(put("/tasks/2/status"), "{\"status\":\"DONE\"}");
        json(put("/tasks/3/status"), "{\"status\":\"IN_PROGRESS\"}");
    }

    @Test
    void filtersTasksByPriority() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"B\",\"priority\":\"HIGH\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"C\",\"priority\":\"HIGH\"}"));
        mvc.perform(put("/tasks/3/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/3/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DONE\"}"));

        mvc.perform(get("/tasks").param("priority", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        mvc.perform(get("/tasks").param("priority", "MEDIUM"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("A"));
        mvc.perform(get("/tasks").param("priority", "LOW"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks").param("priority", "HIGH").param("status", "TODO"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("B"));
        mvc.perform(get("/tasks").param("priority", "HIGH").param("assigneeId", "1"))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("C"));
        mvc.perform(get("/tasks").param("priority", "HIGH").param("unassigned", "true"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/tasks").param("priority", "HIGH").param("overdue", "true"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks").param("priority", "URGENT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("priority"));
    }

    @Test
    void searchesTasksByText() throws Exception {
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Write Docs\",\"priority\":\"HIGH\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Fix bug\",\"description\":\"Update the DOCS site\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"Other\"}"));

        mvc.perform(get("/tasks").param("search", "docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Write Docs"));
        mvc.perform(get("/tasks").param("search", "DOCS").param("priority", "HIGH"))
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/tasks").param("search", "docs").param("sort", "createdAt").param("direction", "desc"))
                .andExpect(jsonPath("$[0].title").value("Fix bug"));
        mvc.perform(get("/tasks").param("search", "nothing"))
                .andExpect(jsonPath("$", hasSize(0)));
        mvc.perform(get("/tasks").param("search", "  "))
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void managesTaskPriority() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"A\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.priority").value("MEDIUM"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"B\",\"priority\":\"HIGH\"}"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"C\",\"priority\":\"URGENT\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/tasks/1/priority").contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"LOW\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priority").value("LOW"));
        mvc.perform(put("/tasks/1/priority").contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"NOPE\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/tasks/1/priority").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/tasks/99/priority").contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"LOW\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"DONE\"}"));
        mvc.perform(put("/tasks/1/priority").contentType(MediaType.APPLICATION_JSON)
                .content("{\"priority\":\"HIGH\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TASK_ALREADY_DONE"));
        mvc.perform(get("/tasks/1")).andExpect(jsonPath("$.priority").value("LOW"));
    }

    @Test
    void addsAndListsComments() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T\"}"));
        mvc.perform(put("/tasks/1/assignee").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":1}"));
        mvc.perform(put("/tasks/1/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DONE\"}"));

        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"authorId\":1,\"text\":\"first\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.author.name").value("Ada"))
                .andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":1,\"text\":\"second\"}"));
        mvc.perform(get("/tasks/1/comments"))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].text").value("first"))
                .andExpect(jsonPath("$[1].text").value("second"));

        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":1,\"text\":\"  \"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":1,\"text\":\"" + "x".repeat(1001) + "\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":1,\"text\":\"" + "x".repeat(1000) + "\"}")).andExpect(status().isCreated());
        mvc.perform(post("/tasks/1/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":9,\"text\":\"hi\"}")).andExpect(status().isNotFound());
        mvc.perform(post("/tasks/9/comments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"authorId\":1,\"text\":\"hi\"}")).andExpect(status().isNotFound());
        mvc.perform(get("/tasks/9/comments")).andExpect(status().isNotFound());
    }

    @Test
    void reportsCompletedTasksPerDay() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"));
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bob\",\"email\":\"bob@example.com\"}"));
        for (int i = 1; i <= 4; i++) {
            mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T" + i + "\"}"));
            mvc.perform(put("/tasks/" + i + "/assignee").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":" + (i == 3 ? 2 : 1) + "}"));
            mvc.perform(put("/tasks/" + i + "/status").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"status\":\"DONE\"}"));
        }
        setCompletedAt(1L, Instant.parse("2026-03-01T23:59:59Z"));
        setCompletedAt(2L, Instant.parse("2026-03-01T00:00:00Z"));
        setCompletedAt(3L, Instant.parse("2026-03-03T10:00:00Z"));
        setCompletedAt(4L, null);

        mvc.perform(get("/reports/completed-tasks?start=2026-02-28&end=2026-03-04"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(3))
                .andExpect(jsonPath("$.days", hasSize(5)))
                .andExpect(jsonPath("$.days[0].date").value("2026-02-28"))
                .andExpect(jsonPath("$.days[0].completed").value(0))
                .andExpect(jsonPath("$.days[1].completed").value(2))
                .andExpect(jsonPath("$.days[2].completed").value(0))
                .andExpect(jsonPath("$.days[3].completed").value(1));
        mvc.perform(get("/reports/completed-tasks?start=2026-03-01&end=2026-03-01&assigneeId=2"))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.days", hasSize(1)));
        mvc.perform(get("/reports/completed-tasks?start=2026-03-01&end=2026-03-03&assigneeId=2"))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/reports/completed-tasks?start=2026-03-01&end=2026-03-03&assigneeId=9"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsInvalidCompletedTasksRange() throws Exception {
        mvc.perform(get("/reports/completed-tasks?end=2026-03-01")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/completed-tasks?start=2026-03-01")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/completed-tasks?start=x&end=2026-03-01")).andExpect(status().isBadRequest());
        mvc.perform(get("/reports/completed-tasks?start=2026-03-02&end=2026-03-01"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/reports/completed-tasks?start=2026-01-01&end=2026-03-31"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.days", hasSize(90)));
        mvc.perform(get("/reports/completed-tasks?start=2026-01-01&end=2026-04-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    private void setCompletedAt(Long id, Instant at) {
        Task task = taskRepository.findById(id).orElseThrow();
        task.setCompletedAt(at);
        taskRepository.save(task);
    }
}