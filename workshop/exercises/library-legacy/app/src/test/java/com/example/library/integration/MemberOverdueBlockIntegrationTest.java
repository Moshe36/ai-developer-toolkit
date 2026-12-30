package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class MemberOverdueBlockIntegrationTest {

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

    private long newCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private long newMember() throws Exception {
        return createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    private void makeOverdue(long copyId, long seconds) {
        Copy copy = copies.findById(copyId).orElseThrow();
        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(seconds));
        copies.save(copy);
    }

    private org.springframework.test.web.servlet.ResultActions tryCheckout(long copyId, long memberId)
            throws Exception {
        return mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"));
    }

    @Test
    void memberWithAnOverdueCopyCannotCheckOutAndCanAgainAfterReturningIt() throws Exception {
        long memberId = newMember();
        long late = newCopy();
        checkout(late, memberId);
        makeOverdue(late, 1);
        long other = newCopy();

        tryCheckout(other, memberId)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_HAS_OVERDUE_COPIES"))
                .andExpect(jsonPath("$.field").value("memberId"));

        mvc.perform(post("/copies/" + late + "/return")).andExpect(status().isOk());
        tryCheckout(other, memberId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CHECKED_OUT"));
    }

    @Test
    void copiesOnLoanButNotYetDueDoNotBlock() throws Exception {
        long memberId = newMember();
        long onTime = newCopy();
        checkout(onTime, memberId);
        makeOverdue(onTime, 0);

        tryCheckout(newCopy(), memberId).andExpect(status().isOk());
    }

    @Test
    void anotherMembersOverdueCopyDoesNotBlock() throws Exception {
        long late = newCopy();
        checkout(late, newMember());
        makeOverdue(late, 86400);

        tryCheckout(newCopy(), newMember()).andExpect(status().isOk());
    }

    @Test
    void refusedCheckoutLeavesTheCopyAvailable() throws Exception {
        long memberId = newMember();
        long late = newCopy();
        checkout(late, memberId);
        makeOverdue(late, 5);
        long other = newCopy();

        tryCheckout(other, memberId).andExpect(status().isConflict());

        mvc.perform(post("/copies/" + other + "/retire")).andExpect(status().isOk());
    }
}
