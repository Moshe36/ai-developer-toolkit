package com.example.tasktracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class HiddenChecksTest {

    @Autowired
    private MockMvc mvc;

    private final ObjectMapper json = new ObjectMapper();

    private String filterParam;

    // ---------------------------------------------------------------- helpers

    private MvcResult send(MockHttpServletRequestBuilder b, String body) throws Exception {
        if (body != null) {
            b = b.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        return mvc.perform(b).andReturn();
    }

    private JsonNode tree(MvcResult r) throws Exception {
        String s = r.getResponse().getContentAsString();
        return s.isBlank() ? json.nullNode() : json.readTree(s);
    }

    private String obj(Object... kv) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < kv.length; i += 2) {
            m.put((String) kv[i], kv[i + 1]);
        }
        return json.writeValueAsString(m);
    }

    private MvcResult createRaw(String title, List<String> labels, String priority) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        if (labels != null) {
            m.put("labels", labels);
        }
        if (priority != null) {
            m.put("priority", priority);
        }
        return send(post("/tasks"), json.writeValueAsString(m));
    }

    private long create(String title, List<String> labels) throws Exception {
        return create(title, labels, null);
    }

    private long create(String title, List<String> labels, String priority) throws Exception {
        MvcResult r = createRaw(title, labels, priority);
        assertEquals(201, r.getResponse().getStatus(),
                "Creating task '" + title + "' with labels " + labels + " should succeed with 201 but got "
                        + r.getResponse().getStatus() + " " + r.getResponse().getContentAsString());
        return tree(r).get("id").asLong();
    }

    private long createMember(String name) throws Exception {
        MvcResult r = send(post("/members"), obj("name", name, "email", name + "@example.com"));
        assertEquals(201, r.getResponse().getStatus(), "Creating a member should work.");
        return tree(r).get("id").asLong();
    }

    private void assign(long taskId, long memberId) throws Exception {
        MvcResult r = send(put("/tasks/" + taskId + "/assignee"), obj("memberId", memberId));
        assertEquals(200, r.getResponse().getStatus(), "Assigning a task should work.");
    }

    private void setStatus(long taskId, String status) throws Exception {
        MvcResult r = send(put("/tasks/" + taskId + "/status"), obj("status", status));
        assertEquals(200, r.getResponse().getStatus(), "Moving task " + taskId + " to " + status + " should work.");
    }

    private JsonNode getTask(long id) throws Exception {
        MvcResult r = mvc.perform(get("/tasks/" + id)).andReturn();
        assertEquals(200, r.getResponse().getStatus(), "GET /tasks/" + id + " should return 200.");
        return tree(r);
    }

    private List<String> labelsOf(JsonNode task) {
        JsonNode l = task.get("labels");
        assertNotNull(l, "Every task response must contain a 'labels' field, but got: " + task);
        assertTrue(l.isArray(), "'labels' must be a JSON list, but got: " + l);
        List<String> out = new ArrayList<>();
        l.forEach(n -> out.add(n.asText()));
        return out;
    }

    private List<String> labelsOf(long id) throws Exception {
        return labelsOf(getTask(id));
    }

    private List<String> lower(List<String> in) {
        return in.stream().map(String::toLowerCase).toList();
    }

    private JsonNode listTasks(String... params) throws Exception {
        MockHttpServletRequestBuilder b = get("/tasks");
        for (int i = 0; i < params.length; i += 2) {
            b = b.param(params[i], params[i + 1]);
        }
        MvcResult r = mvc.perform(b).andReturn();
        assertEquals(200, r.getResponse().getStatus(),
                "GET /tasks with " + List.of(params) + " should return 200 but got " + r.getResponse().getStatus()
                        + " " + r.getResponse().getContentAsString());
        JsonNode t = tree(r);
        assertTrue(t.isArray(), "GET /tasks must return a list.");
        return t;
    }

    private List<String> titles(JsonNode list) {
        List<String> out = new ArrayList<>();
        list.forEach(n -> out.add(n.get("title").asText()));
        return out;
    }

    /** Lists tasks narrowed by a label, plus other query parameters. Needs at least one task to exist. */
    private List<String> byLabel(String label, String... other) throws Exception {
        if (filterParam == null) {
            for (String candidate : List.of("label", "labels")) {
                JsonNode probe = listTasks(candidate, "zz-no-such-label-zz");
                if (probe.size() == 0) {
                    filterParam = candidate;
                    break;
                }
            }
            if (filterParam == null) {
                fail("GET /tasks must accept a query parameter (expected 'label') that narrows the list to tasks "
                        + "carrying that label; a label nobody uses should give an empty list, but all tasks were returned.");
            }
        }
        String[] params = new String[other.length + 2];
        params[0] = filterParam;
        params[1] = label;
        System.arraycopy(other, 0, params, 2, other.length);
        return titles(listTasks(params));
    }

    private Map<String, Long> labelCounts() throws Exception {
        MvcResult r = mvc.perform(get("/labels")).andReturn();
        assertEquals(200, r.getResponse().getStatus(),
                "GET /labels should return 200 but got " + r.getResponse().getStatus());
        JsonNode root = tree(r);
        if (root.isObject()) {
            for (JsonNode f : root) {
                if (f.isArray()) {
                    root = f;
                    break;
                }
            }
        }
        assertTrue(root.isArray(), "GET /labels must return a list of labels with counts, but got: " + root);
        Map<String, Long> out = new LinkedHashMap<>();
        for (JsonNode e : root) {
            assertTrue(e.isObject(), "Each entry of GET /labels must be an object with a label and a count: " + e);
            String name = null;
            Long count = null;
            for (var it = e.fields(); it.hasNext();) {
                var f = it.next();
                if (name == null && f.getValue().isTextual()) {
                    name = f.getValue().asText();
                } else if (count == null && f.getValue().isIntegralNumber()) {
                    count = f.getValue().asLong();
                }
            }
            assertTrue(name != null && count != null,
                    "Each entry of GET /labels needs a label text and a task count number: " + e);
            out.put(name, count);
        }
        return out;
    }

    /** Add/remove operations are not named by the ticket, so the working request shape is discovered. */
    private final class Ops {
        int addShape = -1;
        int removeShape = -1;

        boolean bodyShape() {
            return addShape == 0 || addShape == 1 || addShape == 4;
        }

        MvcResult add(long id, String label) throws Exception {
            return tryAdd(addShape, id, label);
        }

        MvcResult remove(long id, String label) throws Exception {
            return tryRemove(removeShape, id, label);
        }
    }

    private MvcResult tryAdd(int shape, long id, String label) throws Exception {
        return switch (shape) {
            case 0 -> send(post("/tasks/{id}/labels", id), obj("label", label));
            case 1 -> send(post("/tasks/{id}/labels", id), obj("name", label));
            case 2 -> send(put("/tasks/{id}/labels/{l}", id, label), null);
            case 3 -> send(post("/tasks/{id}/labels/{l}", id, label), null);
            default -> send(put("/tasks/{id}/labels", id), obj("label", label));
        };
    }

    private MvcResult tryRemove(int shape, long id, String label) throws Exception {
        return switch (shape) {
            case 0 -> send(delete("/tasks/{id}/labels/{l}", id, label), null);
            case 1 -> send(delete("/tasks/{id}/labels", id).param("label", label), null);
            case 2 -> send(delete("/tasks/{id}/labels", id), obj("label", label));
            default -> send(delete("/tasks/{id}/labels", id), obj("name", label));
        };
    }

    private boolean ok(MvcResult r) {
        int s = r.getResponse().getStatus();
        return s >= 200 && s < 300;
    }

    private Ops ops(boolean needRemove) throws Exception {
        long scratch = create("scratch-for-discovery", null);
        Ops o = new Ops();
        for (int i = 0; i < 5 && o.addShape < 0; i++) {
            MvcResult r = tryAdd(i, scratch, "scratchprobe");
            if (ok(r) && lower(labelsOf(scratch)).contains("scratchprobe")) {
                o.addShape = i;
            }
        }
        assumeTrue(o.addShape >= 0, "Could not discover how a single label is added to an existing task; skipped.");
        for (int i = 0; i < 4 && o.removeShape < 0; i++) {
            MvcResult r = tryRemove(i, scratch, "scratchprobe");
            if (ok(r) && !lower(labelsOf(scratch)).contains("scratchprobe")) {
                o.removeShape = i;
            }
        }
        if (needRemove) {
            assumeTrue(o.removeShape >= 0, "Could not discover how a single label is removed; skipped.");
        }
        return o;
    }

    private void assertRejectedWithField(MvcResult r, String what) throws Exception {
        int s = r.getResponse().getStatus();
        assertEquals(400, s, what + " must be rejected with 400, but got " + s + " "
                + r.getResponse().getContentAsString());
        JsonNode b = tree(r);
        assertTrue(b.hasNonNull("message") && !b.get("message").asText().isBlank(),
                what + ": the error must carry a clear message, got: " + b);
        assertTrue(b.hasNonNull("field") && b.get("field").asText().toLowerCase().contains("label"),
                what + ": the error 'field' must point at the label input (contain 'label'), got: " + b);
    }

    // ----------------------------------------------------------------- checks

    // Real name: A new task, created without labels, shows an empty labels list in the create response, on GET by id and in the list
    @Test
    void check_01() throws Exception {
        MvcResult r = createRaw("Plain", null, null);
        assertEquals(201, r.getResponse().getStatus(), "Creating a task without labels must still work.");
        assertEquals(List.of(), labelsOf(tree(r)), "A new task must show an empty 'labels' list in the create response.");
        long id = tree(r).get("id").asLong();
        assertEquals(List.of(), labelsOf(id), "GET /tasks/{id} must show an empty 'labels' list for a task without labels.");
        JsonNode all = listTasks();
        assertEquals(List.of(), labelsOf(all.get(0)), "GET /tasks must show an empty 'labels' list for a task without labels.");
    }

    // Real name: Labels given at creation are shown ordered alphabetically ignoring case, in every task response, keeping their spelling
    @Test
    void check_02() throws Exception {
        MvcResult r = createRaw("Sorted", List.of("Zeta", "alpha", "Beta", "gamma", "Delta"), null);
        assertEquals(201, r.getResponse().getStatus(), "Creating a task with valid labels must succeed.");
        List<String> expected = List.of("alpha", "Beta", "Delta", "gamma", "Zeta");
        assertEquals(expected, labelsOf(tree(r)),
                "Create response must list labels alphabetically ignoring letter case and keep their spelling.");
        long id = tree(r).get("id").asLong();
        assertEquals(expected, labelsOf(id), "GET /tasks/{id} must list labels alphabetically ignoring letter case.");
        assertEquals(expected, labelsOf(listTasks().get(0)), "GET /tasks must list labels alphabetically ignoring letter case.");
    }

    // Real name: A label is accepted at 30 characters after trimming and may contain letters, digits, spaces, dashes and underscores
    @Test
    void check_03() throws Exception {
        String thirty = "a".repeat(30);
        long id = create("Valid", List.of("  " + thirty + "  ", "Back-end_2 team", "X"));
        List<String> labels = lower(labelsOf(id));
        assertTrue(labels.contains(thirty), "A 30-character label (spaces around it do not count) must be accepted and shown trimmed, got " + labels);
        assertTrue(labels.contains("back-end_2 team"), "Letters, digits, spaces, dashes and underscores must be allowed, got " + labels);
        assertTrue(labels.contains("x"), "A 1-character label must be accepted, got " + labels);
        assertEquals(3, labels.size(), "Exactly the three given labels must be on the task.");
    }

    // Real name: Creating a task with an invalid label (blank, too long, forbidden character) is rejected pointing at the label field and creates nothing
    @Test
    void check_04() throws Exception {
        String[] bad = {"   ", "", "a".repeat(31), "bad!", "a,b", "semi;colon", "hash#tag"};
        for (String label : bad) {
            MvcResult r = createRaw("Invalid", List.of("fine", label), null);
            assertRejectedWithField(r, "Creating a task with label '" + label + "'");
        }
        assertEquals(0, listTasks().size(), "A rejected create request must not leave a task behind.");
    }

    // Real name: At most 10 labels per task: ten distinct labels are accepted at creation, eleven are rejected pointing at the label field
    @Test
    void check_05() throws Exception {
        List<String> ten = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            ten.add("l" + i);
        }
        long id = create("Ten", ten);
        assertEquals(10, labelsOf(id).size(), "A task may carry exactly 10 labels.");

        List<String> eleven = new ArrayList<>(ten);
        eleven.add("l11");
        MvcResult r = createRaw("Eleven", eleven, null);
        assertRejectedWithField(r, "Creating a task with 11 distinct labels");
        assertEquals(1, listTasks().size(), "The rejected task with 11 labels must not have been created.");
    }

    // Real name: Narrowing the task list by a label ignores letter case, excludes other tasks and gives an empty list for an unused label
    @Test
    void check_06() throws Exception {
        create("One", List.of("Docs"));
        create("Two", List.of("backend", "docs"));
        create("Three", List.of("other"));
        create("Four", null);
        assertEquals(List.of("One", "Two"), byLabel("docs"), "Filtering by 'docs' must return the tasks carrying Docs/docs.");
        assertEquals(List.of("One", "Two"), byLabel("DOCS"), "The label filter must ignore letter case.");
        assertEquals(List.of("Two"), byLabel("Backend"), "Filtering by 'Backend' must find the task labelled 'backend'.");
        assertEquals(List.of(), byLabel("nobody-uses-this"), "A label nobody uses must give an empty list, not an error.");
    }

    // Real name: The label filter combines with status, priority, assignee, unassigned, text search and sorting, and every given filter must match
    @Test
    void check_07() throws Exception {
        long member = createMember("Ada");
        create("Alpha", List.of("Docs"), "HIGH");
        long b = create("Beta", List.of("docs", "urgent"), "LOW");
        create("Gamma", List.of("other"), "HIGH");
        assign(b, member);
        setStatus(b, "IN_PROGRESS");

        assertEquals(List.of("Beta"), byLabel("docs", "status", "IN_PROGRESS"), "label + status must both match.");
        assertEquals(List.of("Alpha"), byLabel("docs", "status", "TODO"), "label + status TODO must both match.");
        assertEquals(List.of(), byLabel("docs", "status", "DONE"), "label + a status nobody has must be empty.");
        assertEquals(List.of("Alpha"), byLabel("docs", "priority", "HIGH"), "label + priority must both match.");
        assertEquals(List.of("Beta"), byLabel("docs", "assigneeId", String.valueOf(member)), "label + assigneeId must both match.");
        assertEquals(List.of("Alpha"), byLabel("docs", "unassigned", "true"), "label + unassigned must both match.");
        assertEquals(List.of("Alpha"), byLabel("docs", "search", "alp"), "label + text search must both match.");
        assertEquals(List.of(), byLabel("urgent", "search", "alp"), "label + text search that excludes the task must be empty.");
        assertEquals(List.of("Alpha", "Beta"), byLabel("docs", "sort", "priority", "direction", "desc"),
                "Sorting by priority descending must apply to the label-filtered list (HIGH before LOW).");
        assertEquals(List.of("Beta", "Alpha"), byLabel("docs", "sort", "createdAt", "direction", "desc"),
                "Sorting by creation time descending must apply to the label-filtered list.");
    }

    // Real name: The text search also finds a task through its labels (ignoring case) and still finds tasks through title and description
    @Test
    void check_08() throws Exception {
        create("Write something", List.of("Docs"));
        MvcResult r = send(post("/tasks"), obj("title", "Fix bug", "description", "Update the DOCS site"));
        assertEquals(201, r.getResponse().getStatus());
        create("Docs in title", null);
        create("Unrelated", List.of("Backend-Team"));

        assertEquals(List.of("Write something", "Fix bug", "Docs in title"), titles(listTasks("search", "docs")),
                "Search 'docs' must find tasks by label, description and title.");
        assertEquals(List.of("Docs in title", "Fix bug", "Write something"),
                titles(listTasks("search", "DOC", "priority", "MEDIUM", "sort", "createdAt", "direction", "desc")),
                "Search combined with priority and sorting must still apply all of them.");
        assertEquals(List.of("Unrelated"), titles(listTasks("search", "backend-t")),
                "Search must match a part of a label, ignoring letter case.");
        assertEquals(List.of(), titles(listTasks("search", "nothing-matches")), "Search with no match must be empty.");
    }

    // Real name: GET /labels lists lower-cased labels with the number of tasks carrying them, counting every status, ordered by count then alphabetically
    @Test
    void check_09() throws Exception {
        long member = createMember("Ada");
        create("T1", List.of("Docs", "Backend"));
        long t2 = create("T2", List.of("docs", "Zeta"));
        long t3 = create("T3", List.of("DOCS", "backend"));
        create("T4", List.of("alpha"));
        assign(t2, member);
        setStatus(t2, "IN_PROGRESS");
        assign(t3, member);
        setStatus(t3, "DONE");

        Map<String, Long> counts = labelCounts();
        assertEquals(List.of("docs", "backend", "alpha", "zeta"), new ArrayList<>(counts.keySet()),
                "Labels must be lower case and ordered by count (highest first), then alphabetically ignoring case.");
        assertEquals(3L, counts.get("docs"), "'docs' is on three tasks (TODO, IN_PROGRESS and DONE), so its count must be 3.");
        assertEquals(2L, counts.get("backend"), "'backend' is on two tasks, so its count must be 2.");
        assertEquals(1L, counts.get("alpha"));
        assertEquals(1L, counts.get("zeta"));
    }

    // Real name: GET /labels on a system where no task has labels returns 200 with an empty list
    @Test
    void check_10() throws Exception {
        create("No labels here", null);
        MvcResult r = mvc.perform(get("/labels")).andReturn();
        assertEquals(200, r.getResponse().getStatus(), "GET /labels must exist and return 200 even if no label is in use.");
        assertTrue(tree(r).isArray() && tree(r).size() == 0, "GET /labels must be an empty list when no task has a label, got " + tree(r));
    }

    // Real name: A DONE task keeps showing its labels and stays filterable by them, and reopening it keeps its labels
    @Test
    void check_11() throws Exception {
        long member = createMember("Ada");
        long id = create("Finish", List.of("Docs", "backend"));
        assign(id, member);
        setStatus(id, "DONE");
        assertEquals(List.of("backend", "Docs"), labelsOf(id), "A DONE task must keep showing its labels.");
        assertEquals(List.of("Finish"), byLabel("docs", "status", "DONE"), "A DONE task must be found by its label.");

        MvcResult r = send(post("/tasks/" + id + "/reopen"), null);
        assertEquals(200, r.getResponse().getStatus(), "Reopening a DONE task should work.");
        assertEquals(List.of("backend", "Docs"), labelsOf(tree(r)), "Reopening a task must keep its labels (reopen response).");
        assertEquals(List.of("backend", "Docs"), labelsOf(id), "Reopening a task must keep its labels (GET).");
    }

    // Real name: Existing filters, search, sorting and the other task fields keep working unchanged for tasks created without labels
    @Test
    void check_12() throws Exception {
        long member = createMember("Ada");
        long a = create("Write Docs", null, "HIGH");
        long b = create("Fix bug", null, "LOW");
        assign(b, member);
        setStatus(b, "IN_PROGRESS");
        assertEquals(List.of("Write Docs"), titles(listTasks("search", "docs")), "Title search must still work.");
        assertEquals(List.of("Fix bug"), titles(listTasks("status", "IN_PROGRESS")), "Status filter must still work.");
        assertEquals(List.of("Write Docs"), titles(listTasks("priority", "HIGH")), "Priority filter must still work.");
        assertEquals(List.of("Write Docs", "Fix bug"), titles(listTasks("sort", "priority", "direction", "desc")),
                "Priority sorting must still work.");
        assertEquals("HIGH", getTask(a).get("priority").asText(), "Priority must still be shown.");
        MvcResult bad = send(post("/tasks"), obj("title", ""));
        assertEquals(400, bad.getResponse().getStatus(), "A blank title must still be rejected.");
        assertEquals("title", tree(bad).get("field").asText(), "The blank-title error must still point at 'title'.");
    }

    // Real name: Adding a label already on the task (in any letter case) changes nothing, keeps the first spelling and the list stays sorted
    @Test
    void check_13() throws Exception {
        Ops ops = ops(false);
        long id = create("Dup", List.of("Docs"));
        MvcResult r = ops.add(id, "docs");
        assertTrue(ok(r), "Adding a label the task already has must not be an error, got " + r.getResponse().getStatus());
        r = ops.add(id, "DOCS");
        assertTrue(ok(r), "Adding the same label again in other letter case must not be an error.");
        assertEquals(List.of("Docs"), labelsOf(id), "The label must stay once, with its first spelling 'Docs'.");

        assertTrue(ok(ops.add(id, "beta")), "Adding a new label must work.");
        assertTrue(ok(ops.add(id, "Alpha")), "Adding a second new label must work.");
        assertEquals(List.of("Alpha", "beta", "Docs"), labelsOf(id), "Labels must be shown alphabetically ignoring case after adding.");
        assertTrue(ok(ops.add(id, "alpha")), "Re-adding an existing label must not be an error.");
        assertEquals(List.of("Alpha", "beta", "Docs"), labelsOf(id), "Re-adding an existing label must change nothing.");
    }

    // Real name: Adding or removing a label on a DONE task is rejected like every other change to a finished task, and its labels stay as they were
    @Test
    void check_14() throws Exception {
        Ops ops = ops(true);
        long member = createMember("Ada");
        long id = create("Finished", List.of("Docs"));
        assign(id, member);
        setStatus(id, "DONE");

        MvcResult add = ops.add(id, "newlabel");
        assertEquals(409, add.getResponse().getStatus(), "Adding a label to a DONE task must be rejected with 409.");
        assertEquals("TASK_ALREADY_DONE", tree(add).get("code").asText(), "The rejection must use the existing TASK_ALREADY_DONE code.");
        MvcResult rem = ops.remove(id, "Docs");
        assertEquals(409, rem.getResponse().getStatus(), "Removing a label from a DONE task must be rejected with 409.");
        assertEquals("TASK_ALREADY_DONE", tree(rem).get("code").asText(), "The rejection must use the existing TASK_ALREADY_DONE code.");
        assertEquals(List.of("Docs"), labelsOf(id), "A rejected change must leave the labels of the DONE task untouched.");
    }

    // Real name: Adding an invalid label to an existing task is rejected pointing at the label field and leaves the task's labels unchanged
    @Test
    void check_15() throws Exception {
        Ops ops = ops(false);
        long id = create("Keep", List.of("keep", "Me"));
        List<String> invalid = new ArrayList<>(List.of("bad!", "a,b", "x".repeat(31)));
        if (ops.bodyShape()) {
            invalid.add("   ");
        }
        for (String label : invalid) {
            MvcResult r = ops.add(id, label);
            assertRejectedWithField(r, "Adding label '" + label + "'");
            assertEquals(List.of("keep", "Me"), labelsOf(id), "A rejected label must not change the task (tried '" + label + "').");
        }
    }

    // Real name: A task can never carry more than 10 labels: an 11th distinct label is rejected and the ten existing ones stay
    @Test
    void check_16() throws Exception {
        Ops ops = ops(false);
        List<String> ten = new ArrayList<>();
        for (int i = 1; i <= 10; i++) {
            ten.add("l" + i);
        }
        long id = create("Full", ten.subList(0, 9));
        assertTrue(ok(ops.add(id, "l10")), "Adding the 10th label must work.");
        assertEquals(10, labelsOf(id).size(), "The task should have 10 labels now.");
        MvcResult r = ops.add(id, "l11");
        assertTrue(r.getResponse().getStatus() >= 400 && r.getResponse().getStatus() < 500,
                "Adding an 11th distinct label must be rejected with a client error, got " + r.getResponse().getStatus());
        assertEquals(10, labelsOf(id).size(), "A task must never carry more than 10 labels.");
        assertFalse(lower(labelsOf(id)).contains("l11"), "The rejected 11th label must not be stored.");
    }

    // Real name: Removing a label ignores letter case, removes only that label, and removing a label the task lacks changes nothing
    @Test
    void check_17() throws Exception {
        Ops ops = ops(true);
        long id = create("Rem", List.of("Docs", "backend", "Zeta"));
        MvcResult r = ops.remove(id, "DOCS");
        assertTrue(ok(r), "Removing a label (other letter case) must work, got " + r.getResponse().getStatus());
        assertEquals(List.of("backend", "Zeta"), labelsOf(id), "Only the removed label must disappear.");
        r = ops.remove(id, "never-had-it");
        assertTrue(ok(r), "Removing a label the task does not have must not be an error, got " + r.getResponse().getStatus());
        assertEquals(List.of("backend", "Zeta"), labelsOf(id), "Removing an absent label must change nothing.");
        r = ops.remove(id, "docs");
        assertTrue(ok(r), "Removing a label that was already removed must not be an error.");
        assertEquals(List.of("backend", "Zeta"), labelsOf(id), "Removing the same label twice must change nothing.");
    }

    // Real name: GET /labels and the label filter follow additions and removals: a removed label disappears and counts drop
    @Test
    void check_18() throws Exception {
        Ops ops = ops(true);
        long one = create("One", List.of("Shared", "Solo"));
        long two = create("Two", null);
        assertTrue(ok(ops.add(two, "shared")), "Adding a label must work.");
        assertEquals(2L, labelCounts().get("shared"), "'shared' is on two tasks, so its count must be 2.");
        assertEquals(1L, labelCounts().get("solo"), "'solo' is on one task.");
        assertTrue(ok(ops.remove(one, "SOLO")), "Removing a label must work.");
        assertFalse(labelCounts().containsKey("solo"), "A label no longer on any task must disappear from GET /labels.");
        assertTrue(ok(ops.remove(one, "shared")), "Removing a label must work.");
        assertEquals(1L, labelCounts().get("shared"), "After one removal 'shared' must be counted once.");
        assertEquals(List.of("Two"), byLabel("shared"), "The label filter must follow the removal.");
    }

    // Real name: Adding or removing a label on a task that does not exist is answered with 404 and the same label on another task is unaffected
    @Test
    void check_19() throws Exception {
        Ops ops = ops(true);
        long id = create("Real", List.of("keep"));
        assertEquals(404, ops.add(id + 1000, "keep").getResponse().getStatus(), "Adding a label to an unknown task must give 404.");
        assertEquals(404, ops.remove(id + 1000, "keep").getResponse().getStatus(), "Removing a label from an unknown task must give 404.");
        assertEquals(List.of("keep"), labelsOf(id), "Other tasks must be unaffected.");
    }

    // Real name: A label counted in GET /labels counts tasks, not occurrences: a task carrying a label once adds exactly one to its count
    @Test
    void check_20() throws Exception {
        create("A", List.of("Docs", "docs-extra"));
        create("B", List.of("DOCS"));
        Map<String, Long> counts = labelCounts();
        assertEquals(2L, counts.get("docs"), "Two tasks carry 'docs' (in any letter case), so the count must be 2.");
        assertEquals(1L, counts.get("docs-extra"), "A longer label is a different label and must be counted separately.");
        assertEquals(2, counts.size(), "Only the two distinct labels in use must be listed.");
    }
}
