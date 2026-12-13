package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import com.example.library.domain.Loan;
import com.example.library.repository.LoanRepository;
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
class LoanHistoryRecordingIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    LoanRepository loans;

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

    private void checkout(long copyId, long memberId, int status) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":7}")).andExpect(status().is(status));
    }

    @Test
    void checkoutOpensRecordAndReturnCompletesIt() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        checkout(copyId, memberId, 200);
        List<Loan> open = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
        assertThat(open).hasSize(1);
        assertThat(open.get(0).getMemberId()).isEqualTo(memberId);
        assertThat(open.get(0).getCheckedOutAt()).isEqualTo(FixedClockConfig.NOW);
        assertThat(open.get(0).getDueAt()).isEqualTo(FixedClockConfig.NOW.plusSeconds(7 * 86400));
        assertThat(open.get(0).getReturnedAt()).isNull();

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        List<Loan> closed = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
        assertThat(closed).hasSize(1);
        assertThat(closed.get(0).getId()).isEqualTo(open.get(0).getId());
        assertThat(closed.get(0).getReturnedAt()).isEqualTo(FixedClockConfig.NOW);
    }

    @Test
    void rejectedLendingActionsLeaveNoRecords() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isConflict());
        checkout(copyId, memberId, 200);
        checkout(copyId, memberId, 409);
        mvc.perform(post("/copies/" + copyId + "/retire")).andExpect(status().isConflict());

        assertThat(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId)).hasSize(1);
    }

    @Test
    void repeatedLoansAndRetirementKeepAllRecords() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();

        checkout(copyId, memberId, 200);
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        checkout(copyId, memberId, 200);
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copyId + "/retire")).andExpect(status().isOk());

        List<Loan> all = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
        assertThat(all).hasSize(2).allSatisfy(l -> assertThat(l.getReturnedAt()).isNotNull());
        assertThat(loans.findHistoryByMemberId(memberId)).hasSize(2);
    }

    @Test
    void loansOutliveTheirMember() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId, 200);
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());
        mvc.perform(get("/members")).andExpect(status().isOk());

        assertThat(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId)).singleElement()
                .satisfies(l -> assertThat(l.getMemberId()).isEqualTo(memberId));
    }
}
