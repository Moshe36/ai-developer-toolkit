package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
class MemberSummaryIntegrationTest {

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

    private long newMember() throws Exception {
        return createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private long newCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    @Test
    void newMemberHasAnEmptySummary() throws Exception {
        long memberId = newMember();

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(memberId))
                .andExpect(jsonPath("$.copiesOnLoan").value(0))
                .andExpect(jsonPath("$.overdueCopies").value(0))
                .andExpect(jsonPath("$.reservationsWaiting").value(0))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andExpect(jsonPath("$.loansRemaining").value(5));
    }

    @Test
    void summaryReflectsLoansOverdueReservationsAndBalance() throws Exception {
        long memberId = newMember();
        long overdueCopy = newCopy();
        long onTimeCopy = newCopy();
        long lostCopy = newCopy();
        checkout(overdueCopy, memberId);
        checkout(onTimeCopy, memberId);
        checkout(lostCopy, memberId);
        Copy copy = copies.findById(overdueCopy).orElseThrow();
        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(1));
        copies.save(copy);
        mvc.perform(post("/copies/" + lostCopy + "/lost")).andExpect(status().isOk());
        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":14.25}")).andExpect(status().isCreated());

        long bookId = createId("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
        long otherCopy = createId("/books/" + bookId + "/copies", "{}");
        long other = newMember();
        checkout(otherCopy, other);
        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isCreated());

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(memberId))
                .andExpect(jsonPath("$.copiesOnLoan").value(2))
                .andExpect(jsonPath("$.overdueCopies").value(1))
                .andExpect(jsonPath("$.reservationsWaiting").value(1))
                .andExpect(jsonPath("$.balance").value(0.75))
                .andExpect(jsonPath("$.loansRemaining").value(3));
        mvc.perform(get("/members/" + other + "/summary")).andExpect(jsonPath("$.copiesOnLoan").value(1))
                .andExpect(jsonPath("$.overdueCopies").value(0))
                .andExpect(jsonPath("$.reservationsWaiting").value(0))
                .andExpect(jsonPath("$.balance").value(0.00))
                .andExpect(jsonPath("$.loansRemaining").value(4));
    }

    @Test
    void loansRemainingNeverGoesBelowZeroAndFollowsReturns() throws Exception {
        long memberId = newMember();
        long first = newCopy();
        checkout(first, memberId);
        for (int i = 0; i < 4; i++) {
            checkout(newCopy(), memberId);
        }
        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(jsonPath("$.copiesOnLoan").value(5))
                .andExpect(jsonPath("$.loansRemaining").value(0));

        mvc.perform(post("/copies/" + first + "/return")).andExpect(status().isOk());

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(jsonPath("$.copiesOnLoan").value(4))
                .andExpect(jsonPath("$.loansRemaining").value(1));
    }

    @Test
    void removedUnknownAndMalformedMembersAreRejected() throws Exception {
        long memberId = newMember();
        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/members/999999/summary")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/members/abc/summary")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }
}
