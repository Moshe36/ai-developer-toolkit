package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class MemberTypeLoanLimitIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private String memberJson(String email, String type) {
        return "{\"name\":\"Ada\",\"email\":\"" + email + "\"" + (type == null ? "" : ",\"type\":\"" + type + "\"") + "}";
    }

    private long newMember(String type) throws Exception {
        return createId("/members", memberJson(UUID.randomUUID() + "@example.com", type));
    }

    private long newCopy(long bookId) throws Exception {
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private long newBook() throws Exception {
        return createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
    }

    private void checkoutAll(long memberId, int count) throws Exception {
        long bookId = newBook();
        for (int i = 0; i < count; i++) {
            mvc.perform(post("/copies/" + newCopy(bookId) + "/checkout").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        }
    }

    private void expectLimitReached(long memberId) throws Exception {
        long copyId = newCopy(newBook());
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    private void expectCheckoutAllowed(long memberId) throws Exception {
        long copyId = newCopy(newBook());
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    @Test
    void standardMemberIsLimitedToFive() throws Exception {
        long memberId = newMember(null);
        checkoutAll(memberId, 5);

        expectLimitReached(memberId);
    }

    @Test
    void seniorMemberMayHaveEight() throws Exception {
        long memberId = newMember("SENIOR");
        checkoutAll(memberId, 8);

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.copiesOnLoan").value(8)).andExpect(jsonPath("$.loansRemaining").value(0));
        expectLimitReached(memberId);
    }

    @Test
    void staffMemberMayHaveTwelve() throws Exception {
        long memberId = newMember("STAFF");
        checkoutAll(memberId, 11);

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.loansRemaining").value(1));
        expectCheckoutAllowed(memberId);
        expectLimitReached(memberId);
    }

    @Test
    void summaryShowsTheLimitOfTheType() throws Exception {
        mvc.perform(get("/members/" + newMember("SENIOR") + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.loansRemaining").value(8));
        mvc.perform(get("/members/" + newMember("STAFF") + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.loansRemaining").value(12));
        mvc.perform(get("/members/" + newMember("STANDARD") + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.loansRemaining").value(5));
    }

    @Test
    void raisingTheTypeLiftsTheLimit() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        long memberId = createId("/members", memberJson(email, null));
        checkoutAll(memberId, 5);
        expectLimitReached(memberId);

        mvc.perform(put("/members/" + memberId).contentType(MediaType.APPLICATION_JSON)
                .content(memberJson(email, "SENIOR"))).andExpect(status().isOk());

        expectCheckoutAllowed(memberId);
    }

    @Test
    void loweringTheTypeKeepsOpenLoansButBlocksNewCheckouts() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        long memberId = createId("/members", memberJson(email, "STAFF"));
        checkoutAll(memberId, 7);

        mvc.perform(put("/members/" + memberId).contentType(MediaType.APPLICATION_JSON)
                .content(memberJson(email, null))).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("STANDARD"));

        mvc.perform(get("/members/" + memberId + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.copiesOnLoan").value(7)).andExpect(jsonPath("$.loansRemaining").value(0));
        expectLimitReached(memberId);
    }
}
