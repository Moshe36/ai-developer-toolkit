package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class MemberEditRemoveIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private String uniqueEmail() {
        return UUID.randomUUID() + "@example.com";
    }

    private long createId(String path, String body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private long newMember(String email) throws Exception {
        return createId("/members", "{\"name\":\"Ada\",\"email\":\"" + email + "\"}");
    }

    private ResultActions putMember(Object id, String body) throws Exception {
        return mvc.perform(put("/members/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void editReplacesFieldsAndAllowsKeepingOwnEmail() throws Exception {
        String email = uniqueEmail();
        long id = newMember(email);

        putMember(id, "{\"name\":\"Ada Lovelace\",\"email\":\"" + email.toUpperCase() + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada Lovelace"))
                .andExpect(jsonPath("$.email").value(email.toUpperCase()));
        String fresh = uniqueEmail();
        putMember(id, "{\"name\":\"Ada\",\"email\":\"" + fresh + "\"}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value(fresh));
        newMember(email);
    }

    @Test
    void editWithEmailOfAnotherMemberIsConflict() throws Exception {
        String taken = uniqueEmail();
        newMember(taken);
        long other = newMember(uniqueEmail());

        putMember(other, "{\"name\":\"X\",\"email\":\"" + taken.toUpperCase() + "\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void editValidatesLikeCreate() throws Exception {
        long id = newMember(uniqueEmail());

        putMember(id, "{\"name\":\" \",\"email\":\"a@example.com\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("name"));
        putMember(id, "{\"name\":\"A\",\"email\":\"nope\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("email"));
        putMember(id, "{\"name\":\"A\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void editOrRemoveOfMissingMemberIsNotFound() throws Exception {
        putMember(987654, "{\"name\":\"A\",\"email\":\"a@example.com\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/members/987654"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/members/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void removeWorksWithoutCheckedOutCopiesAndFreesTheEmail() throws Exception {
        String email = uniqueEmail();
        long id = newMember(email);

        mvc.perform(delete("/members/" + id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/members")).andExpect(status().isOk());
        newMember(email);
    }

    @Test
    void removeIsRefusedWhileACopyIsCheckedOutAndAllowedAfterReturn() throws Exception {
        long memberId = newMember(uniqueEmail());
        long bookId = createId("/books", "{\"title\":\"A\",\"author\":\"B\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());

        mvc.perform(delete("/members/" + memberId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_HAS_CHECKED_OUT_COPIES"))
                .andExpect(jsonPath("$.field").isEmpty());

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());
    }
}
