package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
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
@Import(MutableClockConfig.class)
class MemberFeeBlockIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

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

    /** One copy on a one day loan, returned {@code daysAfterCheckout} days later: 0.25 for every full day past due. */
    private long memberWithFeeOfLateDays(long lateDays) throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(1 + lateDays)));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        return memberId;
    }

    private ResultActions tryCheckout(long copyId, long memberId) throws Exception {
        return mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"));
    }

    private ResultActions pay(long memberId, String amount) throws Exception {
        return mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}"));
    }

    @Test
    void balanceOfFiveIsBlockedOnCheckoutAndFlagged() throws Exception {
        long memberId = memberWithFeeOfLateDays(20);

        mvc.perform(get("/members/" + memberId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(5.00)).andExpect(jsonPath("$.blocked").value(true));
        tryCheckout(newCopy(), memberId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_FEE_LIMIT_REACHED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    @Test
    void balanceBelowFiveDoesNotBlock() throws Exception {
        long memberId = memberWithFeeOfLateDays(19);

        mvc.perform(get("/members/" + memberId)).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(4.75)).andExpect(jsonPath("$.blocked").value(false));
        tryCheckout(newCopy(), memberId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CHECKED_OUT"));
    }

    @Test
    void payingTheBalanceBelowTheLimitUnblocksImmediately() throws Exception {
        long memberId = memberWithFeeOfLateDays(24);
        long copyId = newCopy();
        tryCheckout(copyId, memberId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_FEE_LIMIT_REACHED"));

        pay(memberId, "1.00").andExpect(status().isCreated());
        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(5.00))
                .andExpect(jsonPath("$.blocked").value(true));
        pay(memberId, "0.01").andExpect(status().isCreated());

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(4.99))
                .andExpect(jsonPath("$.blocked").value(false));
        tryCheckout(copyId, memberId).andExpect(status().isOk());
    }

    @Test
    void returningAndRenewingAreNotBlockedByTheBalance() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        tryCheckout(copyId, memberId).andExpect(status().isOk());
        long feeCopy = newCopy();
        mvc.perform(post("/copies/" + feeCopy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(30)));
        mvc.perform(post("/copies/" + feeCopy + "/return")).andExpect(status().isOk());

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.blocked").value(true));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
    }

    @Test
    void anotherMembersBalanceDoesNotBlock() throws Exception {
        memberWithFeeOfLateDays(30);

        tryCheckout(newCopy(), newMember()).andExpect(status().isOk());
    }
}
