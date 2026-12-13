package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.library.domain.Copy;
import com.example.library.repository.CopyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class MemberBlockedIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    CopyRepository copies;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long newMember(String email) throws Exception {
        return createId("/members", "{\"name\":\"Ada\",\"email\":\"" + email + "\"}");
    }

    private long checkedOutCopy(long memberId, long dueSecondsBeforeNow) throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        Copy copy = copies.findById(copyId).orElseThrow();
        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(dueSecondsBeforeNow));
        copies.save(copy);
        return copyId;
    }

    @Test
    void newMemberIsNotBlocked() throws Exception {
        String body = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.blocked").value(false))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(body).get("id").asLong();

        mvc.perform(get("/members/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.name").value("Ada"))
                .andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void blockedFlagFollowsOverdueCopiesInEveryMemberResponse() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        long memberId = newMember(email);
        long copyId = checkedOutCopy(memberId, 1);

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.blocked").value(true));
        mvc.perform(get("/members")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + memberId + ")].blocked").value(true));
        mvc.perform(put("/members/" + memberId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada L\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(true));

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void copiesOnLoanButNotYetDueDoNotBlock() throws Exception {
        long memberId = newMember(UUID.randomUUID() + "@example.com");
        checkedOutCopy(memberId, 0);

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void unknownOrMalformedMemberIdIsRejected() throws Exception {
        mvc.perform(get("/members/999999")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/members/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }
}