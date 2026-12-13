package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

class MemberApiTest extends AbstractApiTest {

    @Test
    void createsAndListsMembers() throws Exception {
        postJson("/members", "{\"name\":\"Ada Lovelace\",\"email\":\"ada@example.com\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value("ada@example.com"));

        getJson("/members")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].email").value("ada@example.com"));
    }

    @Test
    void rejectsBlankName() throws Exception {
        postJson("/members", "{\"name\":\" \",\"email\":\"ada@example.com\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "name"))
                .andExpect(jsonPath("$.message").value("Field 'name' must not be blank."));
    }

    @Test
    void rejectsMissingEmail() throws Exception {
        postJson("/members", "{\"name\":\"Ada\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "email"));
    }

    @Test
    void rejectsMalformedEmail() throws Exception {
        postJson("/members", "{\"name\":\"Ada\",\"email\":\"not-an-email\"}")
                .andExpect(status().isBadRequest())
                .andExpect(error("VALIDATION_FAILED", "email"));
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() throws Exception {
        createMember("Ada", "ada@example.com");
        postJson("/members", "{\"name\":\"Other\",\"email\":\"ADA@Example.com\"}")
                .andExpect(status().isConflict())
                .andExpect(error("EMAIL_TAKEN", "email"));
    }

    @Test
    void rejectsMissingBodyAndInvalidJson() throws Exception {
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/members")
                .contentType("application/json"))
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
        postJson("/members", "{not json")
                .andExpect(status().isBadRequest())
                .andExpect(error("MALFORMED_REQUEST", null));
    }
}
