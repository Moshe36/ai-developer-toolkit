package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import com.example.library.domain.Loan;
import com.example.library.repository.LoanRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class LateFeeIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    LoanRepository loans;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long checkedOutCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        long memberId = createId("/members",
                "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        return copyId;
    }

    private void returnAfter(long copyId, Duration sinceCheckout) throws Exception {
        clock.set(FixedClockConfig.NOW.plus(sinceCheckout));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
    }

    @Test
    void loanOnLoanHasNullFee() throws Exception {
        long copyId = checkedOutCopy();

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lateFee").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void onTimeReturnHasZeroFee() throws Exception {
        long copyId = checkedOutCopy();
        returnAfter(copyId, Duration.ofHours(23));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lateFee").value(0.0));
    }

    @Test
    void lessThanADayLateHasZeroFee() throws Exception {
        long copyId = checkedOutCopy();
        returnAfter(copyId, Duration.ofHours(24 + 23));

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(jsonPath("$[0].lateFee").value(0.0));
    }

    @Test
    void threeFullDaysLateCostsSeventyFiveCents() throws Exception {
        long copyId = checkedOutCopy();
        returnAfter(copyId, Duration.ofHours(24 + 3 * 24 + 5));

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(jsonPath("$[0].lateFee").value(0.75));
        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(jsonPath("$[0].lateFee").value(0.75));
    }

    @Test
    void feeIsCappedAndStaysAfterTimePasses() throws Exception {
        long copyId = checkedOutCopy();
        returnAfter(copyId, Duration.ofDays(100));
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(300)));

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(jsonPath("$[0].lateFee").value(10.0));
    }

    @Test
    void feeAlsoShowsInMemberLoans() throws Exception {
        long copyId = checkedOutCopy();
        long memberId = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId).get(0).getMemberId();
        returnAfter(copyId, Duration.ofDays(3));

        mvc.perform(get("/members/" + memberId + "/loans"))
                .andExpect(jsonPath("$[0].lateFee").value(0.5));
    }

    @Test
    void loanReturnedBeforeLateFeesExistedShowsZero() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        Loan legacy = new Loan();
        legacy.setCopyId(copyId);
        legacy.setMemberId(1L);
        legacy.setCheckedOutAt(Instant.parse("2026-01-01T10:00:00Z"));
        legacy.setDueAt(Instant.parse("2026-01-15T10:00:00Z"));
        legacy.setReturnedAt(Instant.parse("2026-03-15T10:00:00Z"));
        loans.save(legacy);

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lateFee").value(0.0));
    }
}