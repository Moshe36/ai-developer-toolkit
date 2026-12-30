package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

class TaskSearchTextApiTest extends AbstractApiTest {

    private ResultActions searchFor(String text) throws Exception {
        return mvc.perform(get("/tasks").param("search", text));
    }

    @Test
    void matchesTitleOrDescriptionIgnoringCase() throws Exception {
        createTask("Write DOCS");
        postJson("/tasks", "{\"title\":\"Plan\",\"description\":\"Update the Docs site\"}").andExpect(status().isCreated());
        createTask("Unrelated");

        getJson("/tasks?search=docs").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Write DOCS"))
                .andExpect(jsonPath("$[1].title").value("Plan"));
        getJson("/tasks?search=SITE").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Plan"));
        searchFor("write docs").andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void noMatchesGiveEmptyArray() throws Exception {
        createTask("Write docs");
        getJson("/tasks?search=nothing").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void blankSearchIsTheSameAsNoSearch() throws Exception {
        createTask("One");
        createTask("Two");
        getJson("/tasks?search=").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        searchFor("  ").andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void wildcardCharactersAreMatchedLiterally() throws Exception {
        createTask("100% done");
        createTask("a_b");
        createTask("plain");
        searchFor("%").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("100% done"));
        searchFor("_").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("a_b"));
    }

    @Test
    void combinesWithOtherFiltersAndSorting() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long first = createTask("Docs first");
        long second = createTask("Docs second");
        createTask("Docs third");
        createTask("Other");
        putJson("/tasks/" + first + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + second + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + second + "/priority", "{\"priority\":\"HIGH\"}").andExpect(status().isOk());

        getJson("/tasks?search=docs&assigneeId=" + ada).andExpect(jsonPath("$.length()").value(2));
        getJson("/tasks?search=docs&unassigned=true").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Docs third"));
        getJson("/tasks?search=docs&priority=HIGH").andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Docs second"));
        getJson("/tasks?search=docs&status=TODO&sort=priority&direction=desc")
                .andExpect(jsonPath("$.length()").value(3)).andExpect(jsonPath("$[0].title").value("Docs second"));
        getJson("/tasks?search=docs&status=DONE").andExpect(jsonPath("$.length()").value(0));
        getJson("/tasks?search=docs&overdue=true").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void invalidOtherParametersStillFailWithSearch() throws Exception {
        getJson("/tasks?search=docs&status=NOPE").andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "status"));
        getJson("/tasks?search=docs&assigneeId=999").andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", "assigneeId"));
    }
}
