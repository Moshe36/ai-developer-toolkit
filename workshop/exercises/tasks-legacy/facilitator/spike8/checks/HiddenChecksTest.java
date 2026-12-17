package com.example.tasktracker.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class HiddenChecksTest {

    private static final Instant BASE = Instant.parse("2026-12-03T08:51:59.450Z");
    private static final AtomicInteger SEQ = new AtomicInteger();
    private static final String[] TASK_FIELDS = { "title", "description", "status", "dueDate", "overdue", "createdAt",
            "completedAt", "priority" };

    static class MutableClock extends Clock {
        volatile Instant now = BASE;

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        @Primary
        MutableClock hiddenChecksClock() {
            return new MutableClock();
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.now = BASE;
    }

    // ---------- helpers ----------

    private static long idOf(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private long newMember(String name) throws Exception {
        String email = "m" + SEQ.incrementAndGet() + "-" + System.nanoTime() + "@example.com";
        String body = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private void setWipLimit(long memberId, int limit) throws Exception {
        mvc.perform(put("/members/{id}/wip-limit", memberId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"wipLimit\":" + limit + "}")).andExpect(status().isOk());
    }

    private long newTask(String title) throws Exception {
        return newTaskFromJson("{\"title\":\"" + title + "\"}");
    }

    private long newTaskFromJson(String json) throws Exception {
        String body = mvc.perform(post("/tasks").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private void assign(long taskId, long memberId) throws Exception {
        mvc.perform(put("/tasks/{id}/assignee", taskId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    private void setStatus(long taskId, String status) throws Exception {
        mvc.perform(put("/tasks/{id}/status", taskId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + status + "\"}")).andExpect(status().isOk());
    }

    private long taskFor(long memberId, String status) throws Exception {
        long id = newTask("t" + SEQ.incrementAndGet());
        assign(id, memberId);
        if (!"TODO".equals(status)) {
            setStatus(id, status);
        }
        return id;
    }

    private String taskJson(long taskId) throws Exception {
        return mvc.perform(get("/tasks/{id}", taskId)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
    }

    private Set<Long> idsOf(long memberId) throws Exception {
        String body = mvc.perform(get("/tasks?assigneeId={id}", memberId)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(body, "$[*].id");
        Set<Long> result = new TreeSet<>();
        ids.forEach(n -> result.add(n.longValue()));
        return result;
    }

    private Map<Long, String> snapshot(long... memberIds) throws Exception {
        Map<Long, String> snap = new LinkedHashMap<>();
        for (long m : memberIds) {
            for (Long t : idsOf(m)) {
                snap.put(t, taskJson(t));
            }
        }
        return snap;
    }

    private MvcResult handOver(long sourceId, long targetId) throws Exception {
        return mvc.perform(post("/members/{id}/hand-over", sourceId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"targetMemberId\": " + targetId + "}")).andReturn();
    }

    private String handOverOk(long sourceId, long targetId) throws Exception {
        MvcResult r = handOver(sourceId, targetId);
        int s = r.getResponse().getStatus();
        assertTrue(s >= 200 && s < 300, "Expected the hand-over from member " + sourceId + " to member " + targetId
                + " to succeed with a 2xx status but got " + s + ": " + r.getResponse().getContentAsString());
        return r.getResponse().getContentAsString();
    }

    private void assertRejected(MvcResult r, String what) throws Exception {
        int s = r.getResponse().getStatus();
        assertTrue(s >= 400 && s < 500, "Expected " + what + " to be rejected with a 4xx status but got " + s + ": "
                + r.getResponse().getContentAsString());
    }

    private static Set<Long> movedIds(String body) {
        List<Number> ids = JsonPath.read(body, "$.tasks[*].id");
        Set<Long> result = new TreeSet<>();
        ids.forEach(n -> result.add(n.longValue()));
        return result;
    }

    private static Set<Long> setOf(Long... ids) {
        return new TreeSet<>(List.of(ids));
    }

    private int workload(long memberId, String field) throws Exception {
        String body = mvc.perform(get("/reports/member-workload")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        List<Number> found = JsonPath.read(body, "$[?(@.memberId==" + memberId + ")]." + field);
        assertEquals(1, found.size(), "Member " + memberId + " should appear once in the member workload report");
        return found.get(0).intValue();
    }

    private int overdueOf(long memberId) throws Exception {
        String body = mvc.perform(get("/reports/overdue-by-member")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        List<Number> found = JsonPath.read(body, "$.members[?(@.memberId==" + memberId + ")].overdue");
        assertEquals(1, found.size(), "Member " + memberId + " should appear once in the overdue-by-member report");
        return found.get(0).intValue();
    }

    private void assertTaskUnchangedExceptOwner(String before, String after, long expectedOwner, String label) {
        for (String f : TASK_FIELDS) {
            assertEquals((Object) JsonPath.read(before, "$." + f), (Object) JsonPath.read(after, "$." + f),
                    label + ": field '" + f + "' must not change in a hand-over");
        }
        assertEquals(expectedOwner, ((Number) JsonPath.read(after, "$.assignee.id")).longValue(),
                label + ": the task should now belong to the target member");
    }

    // ---------- checks ----------

    // Real name: A hand-over moves every TODO and IN_PROGRESS task of the source to the target and reports the count and the moved tasks
    @Test
    void check_01() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long a = taskFor(source, "TODO");
        long b = taskFor(source, "IN_PROGRESS");
        long c = taskFor(source, "TODO");

        String body = handOverOk(source, target);

        assertEquals(3, ((Number) JsonPath.read(body, "$.movedCount")).intValue(),
                "movedCount should be 3 (two TODO and one IN_PROGRESS task)");
        assertEquals(setOf(a, b, c), movedIds(body), "the response should list exactly the three moved tasks");
        assertEquals(setOf(), idsOf(source), "the source member should own no task after the hand-over");
        assertEquals(setOf(a, b, c), idsOf(target), "the target member should own all three tasks");
        List<Number> owners = JsonPath.read(body, "$.tasks[*].assignee.id");
        for (Number o : owners) {
            assertEquals(target, o.longValue(), "every task in the response should show the target as assignee");
        }
    }

    // Real name: Finished tasks stay with the source and are not counted or listed as moved
    @Test
    void check_02() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long open = taskFor(source, "TODO");
        long done1 = taskFor(source, "DONE");
        long done2 = taskFor(source, "DONE");
        String done1Before = taskJson(done1);
        String done2Before = taskJson(done2);

        String body = handOverOk(source, target);

        assertEquals(1, ((Number) JsonPath.read(body, "$.movedCount")).intValue(),
                "only the one open task should be counted as moved");
        assertEquals(setOf(open), movedIds(body), "only the open task should be listed as moved");
        assertEquals(setOf(done1, done2), idsOf(source), "the two DONE tasks must stay with the source member");
        assertEquals(setOf(open), idsOf(target), "the target must receive only the open task");
        assertEquals(done1Before, taskJson(done1), "a DONE task must be completely unchanged");
        assertEquals(done2Before, taskJson(done2), "a DONE task must be completely unchanged");
    }

    // Real name: The target's own tasks of every status stay exactly as they were
    @Test
    void check_03() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(source, "TODO");
        long t1 = taskFor(target, "TODO");
        long t2 = taskFor(target, "IN_PROGRESS");
        long t3 = taskFor(target, "DONE");
        String b1 = taskJson(t1);
        String b2 = taskJson(t2);
        String b3 = taskJson(t3);

        handOverOk(source, target);

        assertEquals(b1, taskJson(t1), "the target's own TODO task must not change");
        assertEquals(b2, taskJson(t2), "the target's own IN_PROGRESS task must not change");
        assertEquals(b3, taskJson(t3), "the target's own DONE task must not change");
        assertEquals(4, idsOf(target).size(), "the target should own its three tasks plus the moved one");
    }

    // Real name: Tasks of other members and unassigned tasks are not touched by a hand-over
    @Test
    void check_04() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long other = newMember("Other");
        taskFor(source, "TODO");
        long otherTodo = taskFor(other, "TODO");
        long otherProgress = taskFor(other, "IN_PROGRESS");
        long unassigned = newTask("nobody");
        String o1 = taskJson(otherTodo);
        String o2 = taskJson(otherProgress);
        String o3 = taskJson(unassigned);

        handOverOk(source, target);

        assertEquals(o1, taskJson(otherTodo), "a third member's TODO task must not change");
        assertEquals(o2, taskJson(otherProgress), "a third member's IN_PROGRESS task must not change");
        assertEquals(o3, taskJson(unassigned), "an unassigned task must stay unassigned and unchanged");
    }

    // Real name: A source with only finished tasks succeeds with zero moved and keeps its finished tasks
    @Test
    void check_05() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long done = taskFor(source, "DONE");

        String body = handOverOk(source, target);

        assertEquals(0, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "movedCount should be 0");
        assertEquals(0, ((List<?>) JsonPath.read(body, "$.tasks")).size(), "tasks should be an empty array");
        assertEquals(setOf(done), idsOf(source), "the finished task must stay with the source");
        assertEquals(setOf(), idsOf(target), "the target must receive nothing");
    }

    // Real name: A source member without any task succeeds with zero moved
    @Test
    void check_06() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");

        String body = handOverOk(source, target);

        assertEquals(0, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "movedCount should be 0");
        assertEquals(0, ((List<?>) JsonPath.read(body, "$.tasks")).size(), "tasks should be an empty array");
    }

    // Real name: Apart from the owner nothing about a moved task changes (title, description, status, priority, due date, created and completed times)
    @Test
    void check_07() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        String due = BASE.plus(Duration.ofDays(30)).toString();
        long a = newTaskFromJson("{\"title\":\"Alpha\",\"description\":\"details a\",\"priority\":\"HIGH\",\"dueDate\":\""
                + due + "\"}");
        long b = newTaskFromJson("{\"title\":\"Beta\",\"description\":\"details b\",\"priority\":\"LOW\"}");
        assign(a, source);
        assign(b, source);
        setStatus(b, "IN_PROGRESS");
        String beforeA = taskJson(a);
        String beforeB = taskJson(b);
        clock.now = BASE.plus(Duration.ofHours(5));

        handOverOk(source, target);

        assertTaskUnchangedExceptOwner(beforeA, taskJson(a), target, "TODO task");
        assertTaskUnchangedExceptOwner(beforeB, taskJson(b), target, "IN_PROGRESS task");
        assertEquals("IN_PROGRESS", JsonPath.read(taskJson(b), "$.status"),
                "a moved in-progress task must stay IN_PROGRESS");
    }

    private long[] overdueSetup(long source) throws Exception {
        String due = BASE.plus(Duration.ofDays(1)).toString();
        long a = newTaskFromJson("{\"title\":\"late a\",\"dueDate\":\"" + due + "\"}");
        long b = newTaskFromJson("{\"title\":\"late b\",\"dueDate\":\"" + due + "\"}");
        long c = newTaskFromJson("{\"title\":\"late c\",\"dueDate\":\"" + due + "\"}");
        assign(a, source);
        assign(b, source);
        assign(c, source);
        setStatus(b, "IN_PROGRESS");
        setStatus(c, "DONE");
        clock.now = BASE.plus(Duration.ofDays(5));
        return new long[] { a, b, c };
    }

    // Real name: Overdue tasks (due date now in the past) can still be handed over and stay overdue with the same due date
    @Test
    void check_08() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long[] t = overdueSetup(source);
        String beforeA = taskJson(t[0]);
        String beforeB = taskJson(t[1]);
        assertEquals(true, JsonPath.read(beforeA, "$.overdue"), "precondition: the task should be overdue");

        String body = handOverOk(source, target);

        assertEquals(2, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "both open overdue tasks move");
        assertTaskUnchangedExceptOwner(beforeA, taskJson(t[0]), target, "overdue TODO task");
        assertTaskUnchangedExceptOwner(beforeB, taskJson(t[1]), target, "overdue IN_PROGRESS task");
    }

    // Real name: The overdue-by-member report and the overdue task list attribute moved overdue tasks to the target
    @Test
    void check_09() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        long[] t = overdueSetup(source);
        assertEquals(2, overdueOf(source), "precondition: the source has two overdue tasks");
        assertEquals(0, overdueOf(target), "precondition: the target has no overdue task");

        handOverOk(source, target);

        assertEquals(0, overdueOf(source), "the source should carry no overdue task after the hand-over");
        assertEquals(2, overdueOf(target), "the target should carry the two moved overdue tasks");
        String list = mvc.perform(get("/tasks?overdue=true&assigneeId={id}", target)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        List<Number> ids = JsonPath.read(list, "$[*].id");
        assertEquals(2, ids.size(), "the overdue list of the target should have the two moved tasks");
        assertFalse(ids.stream().anyMatch(n -> n.longValue() == t[2]), "the DONE task is not overdue nor moved");
    }

    // Real name: The member workload report shows the open work on the target and only finished work on the source
    @Test
    void check_10() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(source, "TODO");
        taskFor(source, "TODO");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "DONE");
        taskFor(target, "TODO");

        handOverOk(source, target);

        assertEquals(0, workload(source, "open"), "source should have no open task in the workload report");
        assertEquals(1, workload(source, "done"), "source keeps its one finished task in the workload report");
        assertEquals(4, workload(target, "open"), "target should have its own open task plus three moved");
        assertEquals(0, workload(target, "done"), "target should have no finished task");
    }

    // Real name: The task counts report for each member reflects the new owners
    @Test
    void check_11() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(source, "TODO");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "DONE");

        handOverOk(source, target);

        String s = mvc.perform(get("/reports/task-counts?assigneeId={id}", source)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String t = mvc.perform(get("/reports/task-counts?assigneeId={id}", target)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertEquals(0, ((Number) JsonPath.read(s, "$.byStatus.TODO")).intValue(), "source TODO count");
        assertEquals(0, ((Number) JsonPath.read(s, "$.byStatus.IN_PROGRESS")).intValue(), "source IN_PROGRESS count");
        assertEquals(1, ((Number) JsonPath.read(s, "$.byStatus.DONE")).intValue(), "source DONE count");
        assertEquals(1, ((Number) JsonPath.read(t, "$.byStatus.TODO")).intValue(), "target TODO count");
        assertEquals(2, ((Number) JsonPath.read(t, "$.byStatus.IN_PROGRESS")).intValue(), "target IN_PROGRESS count");
        assertEquals(0, ((Number) JsonPath.read(t, "$.byStatus.DONE")).intValue(), "target DONE count");
    }

    // Real name: Taking over in-progress tasks beyond the target's limit moves nothing at all, not even the TODO tasks, and explains why
    @Test
    void check_12() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "TODO");
        taskFor(source, "TODO");
        taskFor(target, "IN_PROGRESS");
        taskFor(target, "IN_PROGRESS");
        taskFor(target, "IN_PROGRESS");
        Map<Long, String> before = snapshot(source, target);

        MvcResult r = handOver(source, target);
        assertRejected(r, "a hand-over that pushes the target above its WIP limit");
        String body = r.getResponse().getContentAsString();
        assertNotNull(JsonPath.read(body, "$.code"), "the rejection should carry the documented error code");
        assertFalse(((String) JsonPath.read(body, "$.message")).isBlank(),
                "the rejection should tell the operator why in the message");
        assertEquals(before, snapshot(source, target), "no task may change owner or anything else after a rejection");
    }

    // Real name: A hand-over that brings the target exactly to its WIP limit is accepted
    @Test
    void check_13() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        setWipLimit(target, 3);
        taskFor(target, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "TODO");
        taskFor(source, "DONE");

        String body = handOverOk(source, target);

        assertEquals(3, ((Number) JsonPath.read(body, "$.movedCount")).intValue(), "three open tasks move");
        assertEquals(4, idsOf(target).size(), "target owns its own task plus the three moved ones");
    }

    // Real name: Only the target's IN_PROGRESS tasks count against its limit, not its TODO or DONE tasks
    @Test
    void check_14() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        setWipLimit(target, 2);
        taskFor(target, "TODO");
        taskFor(target, "TODO");
        taskFor(target, "TODO");
        taskFor(target, "DONE");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");

        String body = handOverOk(source, target);

        assertEquals(2, ((Number) JsonPath.read(body, "$.movedCount")).intValue(),
                "two in-progress tasks fit the limit of 2 because the target has none in progress");
    }

    // Real name: The target's own (raised) WIP limit is used, not the default limit
    @Test
    void check_15() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        setWipLimit(source, 8);
        setWipLimit(target, 8);
        for (int i = 0; i < 6; i++) {
            taskFor(source, "IN_PROGRESS");
        }

        String body = handOverOk(source, target);

        assertEquals(6, ((Number) JsonPath.read(body, "$.movedCount")).intValue(),
                "six in-progress tasks fit the target's own limit of 8");
        assertEquals(6, idsOf(target).size(), "the target should own all six tasks");
    }

    // Real name: A target whose limit was lowered below what it already carries cannot take over more in-progress work
    @Test
    void check_16() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(target, "IN_PROGRESS");
        taskFor(target, "IN_PROGRESS");
        setWipLimit(target, 1);
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "TODO");
        Map<Long, String> before = snapshot(source, target);

        MvcResult r = handOver(source, target);

        assertRejected(r, "taking over an in-progress task for a target already above its limit");
        assertEquals(before, snapshot(source, target), "nothing may change after the rejection");
    }

    // Real name: A target exactly at its limit can still take over a source that has no in-progress tasks
    @Test
    void check_17() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        for (int i = 0; i < 5; i++) {
            taskFor(target, "IN_PROGRESS");
        }
        taskFor(source, "TODO");
        taskFor(source, "TODO");
        taskFor(source, "DONE");

        String body = handOverOk(source, target);

        assertEquals(2, ((Number) JsonPath.read(body, "$.movedCount")).intValue(),
                "TODO tasks do not add to the in-progress work of the target, so both move");
    }

    // Real name: Handing over to oneself is rejected and changes nothing
    @Test
    void check_18() throws Exception {
        long source = newMember("Src");
        taskFor(source, "TODO");
        taskFor(source, "IN_PROGRESS");
        Map<Long, String> before = snapshot(source);

        MvcResult r = handOver(source, source);

        assertRejected(r, "a hand-over where source and target are the same member");
        assertEquals(before, snapshot(source), "no task may change after the rejection");
    }

    // Real name: An unknown target member is rejected and the source keeps all its tasks
    @Test
    void check_19() throws Exception {
        long source = newMember("Src");
        taskFor(source, "TODO");
        taskFor(source, "IN_PROGRESS");
        Map<Long, String> before = snapshot(source);

        MvcResult r = handOver(source, 987654321L);

        assertRejected(r, "a hand-over to a member that does not exist");
        assertEquals(before, snapshot(source), "no task may change after the rejection");
    }

    // Real name: An unknown source member is rejected and the target's tasks stay unchanged
    @Test
    void check_20() throws Exception {
        long target = newMember("Tgt");
        taskFor(target, "TODO");
        Map<Long, String> before = snapshot(target);

        MvcResult r = handOver(987654321L, target);

        assertRejected(r, "a hand-over from a member that does not exist");
        assertEquals(before, snapshot(target), "the target's tasks must not change after the rejection");
    }

    // Real name: A request without a target member is rejected and changes nothing
    @Test
    void check_21() throws Exception {
        long source = newMember("Src");
        taskFor(source, "TODO");
        Map<Long, String> before = snapshot(source);

        MvcResult r = mvc.perform(post("/members/{id}/hand-over", source).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andReturn();

        assertRejected(r, "a hand-over request without targetMemberId");
        assertEquals(before, snapshot(source), "no task may change after the rejection");
    }

    // Real name: After a hand-over the target's capacity is used up and the source's capacity is free again
    @Test
    void check_22() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        setWipLimit(source, 2);
        setWipLimit(target, 3);
        taskFor(target, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        taskFor(source, "IN_PROGRESS");
        handOverOk(source, target);

        long extraTarget = taskFor(target, "TODO");
        mvc.perform(put("/tasks/{id}/status", extraTarget).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}")).andExpect(status().isConflict());

        long extraSource = taskFor(source, "TODO");
        mvc.perform(put("/tasks/{id}/status", extraSource).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"IN_PROGRESS\"}")).andExpect(status().isOk());
    }

    // Real name: Repeating a hand-over moves nothing the second time and both members still exist unchanged
    @Test
    void check_23() throws Exception {
        long source = newMember("Src");
        long target = newMember("Tgt");
        taskFor(source, "TODO");
        taskFor(source, "IN_PROGRESS");
        String sourceBefore = mvc.perform(get("/members/{id}", source)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        handOverOk(source, target);
        Map<Long, String> after = snapshot(source, target);

        String second = handOverOk(source, target);

        assertEquals(0, ((Number) JsonPath.read(second, "$.movedCount")).intValue(),
                "the source has no open tasks left, so the repeat moves nothing");
        assertEquals(after, snapshot(source, target), "a repeated hand-over must not change anything");
        String sourceAfter = mvc.perform(get("/members/{id}", source)).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        assertEquals(sourceBefore, sourceAfter, "the source member itself must be unchanged and still exist");
    }
}
