package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class MemberLookupApiTest extends AbstractApiTest {

    @Test
    void fetchesSingleMemberWithListFields() throws Exception {
        long id = createMember("Ada Lovelace", "ada@example.com");
        createMember("Bob", "bob@example.com");

        getJson("/members/" + id).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.wipLimit").value(5))
                .andExpect(jsonPath("$.length()").value(4));
    }

    @Test
    void reflectsRenamedMember() throws Exception {
        long id = createMember("Ada", "ada@example.com");
        putJson("/members/" + id + "/name", "{\"name\":\"Ada King\"}").andExpect(status().isOk());

        getJson("/members/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Ada King"));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        getJson("/members/12345").andExpect(status().isNotFound()).andExpect(error("NOT_FOUND", null));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        getJson("/members/abc").andExpect(status().isBadRequest()).andExpect(error("INVALID_PARAMETER", "id"));
    }
}
