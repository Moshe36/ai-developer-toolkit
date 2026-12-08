package com.example.tasktracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class HiddenChecksTest {

    private static final long MISSING_ID = 99999L;

    @Autowired
    private MockMvc mvc;

    private int counter = 0;

    // ---------- helpers ----------

    private long member(String name) throws Exception {
        counter++;
        String body = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"email\":\"" + name.toLowerCase() + counter + "@example.com\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private void wipLimit(long memberId, int limit) throws Exception {
        mvc.perform(put("/members/{id}/wip-limit", memberId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"wipLimit\":" + limit + "}"))
                .andExpect(status().isOk());
    }

    private long task(String title, String description, String priority, String dueDate) throws Exception {
        StringBuilder json = new StringBuilder("{\"title\":\"" + title + "\"");
        if (description != null) {
            json.append(",\"description\":\"").append(description).append("\"");
        }
        if (priority != null) {
            json.append(",\"priority\":\"").append(priority).append("\"");
        }
        if (dueDate != null) {
            json.append(",\"dueDate\":\"").append(dueDate).append("\"");
        }
        json.append("}");
        String body = mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content(json.toString()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long task(String title) throws Exception {
        return task(title, null, null, null);
    }

    private long taskFor(long memberId, String title, String status) throws Exception {
        long id = task(title);
        mvc.perform(put("/tasks/{id}/assignee", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":" + memberId + "}"))
                .andExpect(status().isOk());
        if (!"TODO".equals(status)) {
            setStatus(id, status);
        }
        return id;
    }

    private void setStatus(long taskId, String status) throws Exception {
        mvc.perform(put("/tasks/{id}/status", taskId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk());
    }

    private MvcResult handover(long fromId, Object toId) throws Exception {
        return mvc.perform(post("/members/{id}/handover", fromId).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"toMemberId\":" + toId + "}"))
                .andReturn();
    }

    private MvcResult handoverOk(long fromId, long toId) throws Exception {
        MvcResult result = handover(fromId, toId);
        assertTrue(result.getResponse().getStatus() >= 200 && result.getResponse().getStatus() < 300,
                "Handover from member " + fromId + " to member " + toId + " should succeed with a 2xx status but got "
                        + result.getResponse().getStatus() + " body: " + result.getResponse().getContentAsString());
        return result;
    }

    private void assertRejectedAndNothingChanged(MvcResult result, String before, String what) throws Exception {
        int s = result.getResponse().getStatus();
        assertTrue(s >= 400 && s < 500, what + ": expected a 4xx rejection but got " + s + " body: "
                + result.getResponse().getContentAsString());
        assertEquals(before, snapshot(), what + ": rejected handover must not change any task or member");
    }

    private String snapshot() throws Exception {
        String tasks = mvc.perform(get("/tasks")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        String members = mvc.perform(get("/members")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        return tasks + "\n" + members;
    }

    private String getTask(long id) throws Exception {
        return mvc.perform(get("/tasks/{id}", id)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private Set<Long> idsOf(String arrayJson) {
        List<Number> ids = JsonPath.read(arrayJson, "$[*].id");
        Set<Long> out = new HashSet<>();
        for (Number n : ids) {
            out.add(n.longValue());
        }
        return out;
    }

    private Set<Long> tasksOf(long memberId) throws Exception {
        return idsOf(mvc.perform(get("/tasks?assigneeId={id}", memberId)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString());
    }

    private Set<Long> tasksOf(long memberId, String status) throws Exception {
        return idsOf(mvc.perform(get("/tasks?assigneeId={id}&status={s}", memberId, status)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    private Set<Long> returnedTaskIds(MvcResult result) throws Exception {
        List<Number> ids = JsonPath.read(result.getResponse().getContentAsString(), "$.taskIds");
        Set<Long> out = new HashSet<>();
        for (Number n : ids) {
            out.add(n.longValue());
        }
        return out;
    }

    private String future(int days) {
        return Instant.now().plus(days, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS).toString();
    }

    // ---------- checks ----------

    // Real name: Handover moves every TODO and IN_PROGRESS task of the first member to the second member and reports them
    @Test
    void check_01() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long t1 = taskFor(a, "one", "TODO");
        long t2 = taskFor(a, "two", "IN_PROGRESS");
        long t3 = taskFor(a, "three", "TODO");

        MvcResult r = handoverOk(a, b);
        String body = r.getResponse().getContentAsString();
        assertEquals(a, ((Number) JsonPath.read(body, "$.fromMemberId")).longValue(), "fromMemberId should echo the giving member");
        assertEquals(b, ((Number) JsonPath.read(body, "$.toMemberId")).longValue(), "toMemberId should echo the receiving member");
        assertEquals(3, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "movedCount should be 3");
        assertEquals(Set.of(t1, t2, t3), returnedTaskIds(r), "taskIds should list exactly the three open tasks");
        assertEquals(Set.of(t1, t2, t3), tasksOf(b), "all three open tasks should now be assigned to the second member");
        assertEquals(Set.of(), tasksOf(a), "the first member should have no tasks left");
    }

    // Real name: DONE tasks stay with the first member and are not reported as moved
    @Test
    void check_02() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long done1 = taskFor(a, "finished", "DONE");
        long open1 = taskFor(a, "open", "TODO");

        MvcResult r = handoverOk(a, b);
        assertEquals(Set.of(open1), returnedTaskIds(r), "taskIds should contain only the open task");
        assertEquals(1, ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.movedCount")).intValue(),
                "movedCount should be 1");
        assertEquals(Set.of(done1), tasksOf(a), "the DONE task must remain with the first member");
        assertEquals(Set.of(open1), tasksOf(b), "only the open task goes to the second member");
        assertEquals("DONE", JsonPath.read(getTask(done1), "$.status"), "the DONE task must stay DONE");
    }

    // Real name: Moved tasks keep status, title, description, priority, due date and creation data; only the assignee changes
    @Test
    void check_03() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long t1 = task("Write report", "details here", "HIGH", future(20));
        long t2 = task("Fix bug", null, "LOW", null);
        for (long t : new long[] {t1, t2}) {
            mvc.perform(put("/tasks/{id}/assignee", t).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":" + a + "}")).andExpect(status().isOk());
        }
        setStatus(t1, "IN_PROGRESS");
        String before1 = getTask(t1);
        String before2 = getTask(t2);

        handoverOk(a, b);

        for (long[] pair : new long[][] {{t1}, {t2}}) {
            long t = pair[0];
            String beforeJson = t == t1 ? before1 : before2;
            String after = getTask(t);
            for (String field : new String[] {"title", "description", "status", "priority", "dueDate", "createdAt"}) {
                Object x = JsonPath.read(beforeJson, "$." + field);
                Object y = JsonPath.read(after, "$." + field);
                assertEquals(x, y, "field '" + field + "' of task " + t + " must not change in a handover");
            }
            assertEquals(b, ((Number) JsonPath.read(after, "$.assignee.id")).longValue(),
                    "task " + t + " should now belong to the second member");
        }
    }

    // Real name: Tasks of the receiving member and of third members are untouched, as are unassigned tasks
    @Test
    void check_04() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long c = member("Cy");
        long mine = taskFor(a, "a-task", "TODO");
        long bobs = taskFor(b, "b-task", "IN_PROGRESS");
        long cys = taskFor(c, "c-task", "TODO");
        long loose = task("nobody");

        handoverOk(a, b);

        assertEquals(Set.of(bobs, mine), tasksOf(b), "second member should have own plus moved task");
        assertEquals(Set.of(cys), tasksOf(c), "third member's tasks must be untouched");
        assertEquals(Set.of(loose), idsOf(mvc.perform(get("/tasks?unassigned=true")).andReturn().getResponse()
                .getContentAsString()), "the unassigned task must remain unassigned");
    }

    // Real name: A first member without open tasks gives a successful handover with zero tasks moved and changes nothing
    @Test
    void check_05() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long done = taskFor(a, "finished", "DONE");
        long bobs = taskFor(b, "bobs", "TODO");
        String before = snapshot();

        MvcResult r = handoverOk(a, b);
        String body = r.getResponse().getContentAsString();
        assertEquals(0, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "movedCount should be 0");
        assertEquals(Set.of(), returnedTaskIds(r), "taskIds should be empty");
        assertEquals(before, snapshot(), "nothing may change when there is nothing to hand over");
        assertEquals(Set.of(done), tasksOf(a), "done task stays");
        assertEquals(Set.of(bobs), tasksOf(b), "receiving member unchanged");
    }

    // Real name: A member with no tasks at all can hand over successfully with zero moved
    @Test
    void check_06() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        MvcResult r = handoverOk(a, b);
        assertEquals(0, ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.movedCount")).intValue(),
                "movedCount should be 0 for a member without tasks");
        assertEquals(Set.of(), returnedTaskIds(r), "taskIds should be empty for a member without tasks");
    }

    // Real name: Handing over to oneself is rejected and changes nothing
    @Test
    void check_07() throws Exception {
        long a = member("Ann");
        member("Bob");
        taskFor(a, "one", "TODO");
        taskFor(a, "two", "IN_PROGRESS");
        String before = snapshot();
        assertRejectedAndNothingChanged(handover(a, a), before, "handover to the same member");
    }

    // Real name: Handing over to a member that does not exist is rejected and changes nothing
    @Test
    void check_08() throws Exception {
        long a = member("Ann");
        taskFor(a, "one", "TODO");
        taskFor(a, "two", "IN_PROGRESS");
        String before = snapshot();
        assertRejectedAndNothingChanged(handover(a, MISSING_ID), before, "handover to a missing member");
    }

    // Real name: Handing over from a member that does not exist is rejected and changes nothing
    @Test
    void check_09() throws Exception {
        long b = member("Bob");
        member("Ann");
        taskFor(b, "bobs", "TODO");
        String before = snapshot();
        assertRejectedAndNothingChanged(handover(MISSING_ID, b), before, "handover from a missing member");
    }

    // Real name: A request without toMemberId is rejected and changes nothing
    @Test
    void check_10() throws Exception {
        long a = member("Ann");
        member("Bob");
        taskFor(a, "one", "TODO");
        String before = snapshot();
        MvcResult r = mvc.perform(post("/members/{id}/handover", a).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn();
        assertRejectedAndNothingChanged(r, before, "handover without toMemberId");
    }

    // Real name: A handover that would exceed the receiver's WIP limit moves nothing, not even the TODO tasks
    @Test
    void check_11() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        wipLimit(b, 2);
        taskFor(b, "bob-wip", "IN_PROGRESS");
        taskFor(a, "todo-first", "TODO");
        taskFor(a, "wip-1", "IN_PROGRESS");
        taskFor(a, "wip-2", "IN_PROGRESS");
        taskFor(a, "todo-last", "TODO");
        String before = snapshot();

        assertRejectedAndNothingChanged(handover(a, b), before, "handover exceeding the WIP limit (1 + 2 > 2)");
        assertEquals(4, tasksOf(a).size(), "all four tasks must still belong to the first member");
    }

    // Real name: A handover that lands exactly on the receiver's WIP limit is allowed
    @Test
    void check_12() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        wipLimit(b, 3);
        taskFor(b, "bob-wip", "IN_PROGRESS");
        long w1 = taskFor(a, "wip-1", "IN_PROGRESS");
        long w2 = taskFor(a, "wip-2", "IN_PROGRESS");

        MvcResult r = handoverOk(a, b);
        assertEquals(Set.of(w1, w2), returnedTaskIds(r), "both in-progress tasks should be reported moved");
        assertEquals(3, tasksOf(b, "IN_PROGRESS").size(), "second member should now have exactly 3 tasks in progress");
    }

    // Real name: Only IN_PROGRESS tasks count toward the limit; the receiver's TODO tasks and moved TODO tasks do not
    @Test
    void check_13() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        wipLimit(b, 1);
        taskFor(b, "bob-todo-1", "TODO");
        taskFor(b, "bob-todo-2", "TODO");
        taskFor(b, "bob-todo-3", "TODO");
        taskFor(a, "todo-1", "TODO");
        taskFor(a, "todo-2", "TODO");
        taskFor(a, "wip", "IN_PROGRESS");

        MvcResult r = handoverOk(a, b);
        assertEquals(3, ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.movedCount")).intValue(),
                "all three open tasks should move because only one is in progress and the limit is 1");
        assertEquals(6, tasksOf(b).size(), "second member should hold all six tasks");
    }

    // Real name: A receiver already at the limit rejects a handover containing an in-progress task and nothing moves
    @Test
    void check_14() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        wipLimit(b, 1);
        taskFor(b, "bob-wip", "IN_PROGRESS");
        taskFor(a, "todo", "TODO");
        taskFor(a, "wip", "IN_PROGRESS");
        String before = snapshot();

        assertRejectedAndNothingChanged(handover(a, b), before, "handover to a member already at the WIP limit");
    }

    // Real name: Moved in-progress tasks count against the receiver afterwards, so starting another task is blocked at the limit
    @Test
    void check_15() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        wipLimit(b, 2);
        taskFor(a, "wip-1", "IN_PROGRESS");
        taskFor(a, "wip-2", "IN_PROGRESS");
        handoverOk(a, b);

        long extra = taskFor(b, "extra", "TODO");
        mvc.perform(put("/tasks/{id}/status", extra).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isConflict());
        assertEquals("TODO", JsonPath.read(getTask(extra), "$.status"), "the extra task must stay TODO");
    }

    // Real name: The workload report shows the first member's open work moved to the receiver while done counts stay
    @Test
    void check_16() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        taskFor(a, "t1", "TODO");
        taskFor(a, "t2", "IN_PROGRESS");
        taskFor(a, "t3", "DONE");
        taskFor(b, "t4", "TODO");

        handoverOk(a, b);

        String report = mvc.perform(get("/reports/member-workload")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        List<Number> openA = JsonPath.read(report, "$[?(@.memberId==" + a + ")].open");
        List<Number> doneA = JsonPath.read(report, "$[?(@.memberId==" + a + ")].done");
        List<Number> openB = JsonPath.read(report, "$[?(@.memberId==" + b + ")].open");
        List<Number> doneB = JsonPath.read(report, "$[?(@.memberId==" + b + ")].done");
        assertEquals(0, openA.get(0).intValue(), "first member should have 0 open tasks");
        assertEquals(1, doneA.get(0).intValue(), "first member keeps 1 done task");
        assertEquals(3, openB.get(0).intValue(), "second member should have 3 open tasks");
        assertEquals(0, doneB.get(0).intValue(), "second member has no done tasks");
    }

    // Real name: Repeating the same handover a second time succeeds with zero moved
    @Test
    void check_17() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long t = taskFor(a, "one", "TODO");
        MvcResult first = handoverOk(a, b);
        assertEquals(Set.of(t), returnedTaskIds(first), "first handover moves the task");
        MvcResult second = handoverOk(a, b);
        assertEquals(0, ((Number) JsonPath.read(second.getResponse().getContentAsString(), "$.movedCount")).intValue(),
                "second handover has nothing left to move");
        assertEquals(Set.of(t), tasksOf(b), "task stays with the second member");
    }

    // Real name: Handing the work back moves everything the other member now holds, including their own earlier tasks
    @Test
    void check_18() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long ta = taskFor(a, "a", "TODO");
        long tb = taskFor(b, "b", "IN_PROGRESS");
        handoverOk(a, b);
        MvcResult back = handoverOk(b, a);
        assertEquals(Set.of(ta, tb), returnedTaskIds(back), "reverse handover should list both open tasks");
        assertEquals(Set.of(ta, tb), tasksOf(a), "first member should hold both tasks again");
        assertEquals(Set.of(), tasksOf(b), "second member should hold nothing");
    }

    // Real name: movedCount always equals the number of listed taskIds, with no duplicates
    @Test
    void check_19() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        for (int i = 0; i < 4; i++) {
            taskFor(a, "t" + i, i % 2 == 0 ? "TODO" : "IN_PROGRESS");
        }
        taskFor(a, "d", "DONE");
        MvcResult r = handoverOk(a, b);
        List<Number> ids = JsonPath.read(r.getResponse().getContentAsString(), "$.taskIds");
        int count = ((Number) JsonPath.read(r.getResponse().getContentAsString(), "$.movedCount")).intValue();
        assertEquals(ids.size(), count, "movedCount must equal the length of taskIds");
        assertEquals(4, new ArrayList<>(new HashSet<>(ids)).size(), "taskIds must contain 4 distinct ids");
    }

    // Real name: A failed WIP handover leaves the receiver able to receive a smaller handover later
    @Test
    void check_20() throws Exception {
        long a = member("Ann");
        long b = member("Bob");
        long c = member("Cy");
        wipLimit(b, 1);
        taskFor(a, "wip-1", "IN_PROGRESS");
        taskFor(a, "wip-2", "IN_PROGRESS");
        String before = snapshot();
        assertRejectedAndNothingChanged(handover(a, b), before, "handover of two in-progress tasks to limit 1");

        MvcResult ok = handoverOk(a, c);
        assertEquals(2, ((Number) JsonPath.read(ok.getResponse().getContentAsString(), "$.movedCount")).intValue(),
                "a handover to a member with the default limit should still work after the failed one");
    }
}