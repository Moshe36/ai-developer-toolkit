package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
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
class RenewIntegrationTest {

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

    private long checkedOutCopy() throws Exception {
        long copyId = newCopy();
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}")).andExpect(status().isOk());
        return copyId;
    }

    @Test
    void renewExtendsDueDateByFourteenDaysAndCountsRenewals() throws Exception {
        long copyId = checkedOutCopy();

        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.checkedOutAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-31T08:51:55Z"))
                .andExpect(jsonPath("$.renewals").value(1));
        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value("2027-01-14T08:51:55Z"))
                .andExpect(jsonPath("$.renewals").value(2));

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dueAt").value("2027-01-14T08:51:55Z"))
                .andExpect(jsonPath("$[0].returnedAt").isEmpty());
    }

    @Test
    void thirdRenewalIsRefusedAndLeavesCopyUnchanged() throws Exception {
        long copyId = checkedOutCopy();
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk());

        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RENEWAL_LIMIT_REACHED"))
                .andExpect(jsonPath("$.field").isEmpty());

        Copy copy = copies.findById(copyId).orElseThrow();
        assertThat(copy.getRenewals()).isEqualTo(2);
        assertThat(copy.getDueAt()).isEqualTo(Instant.parse("2027-01-14T08:51:55Z"));
    }

    @Test
    void returnResetsRenewalsForTheNextLoan() throws Exception {
        long copyId = checkedOutCopy();
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk());

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(0));
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(0))
                .andExpect(jsonPath("$.dueAt").value("2026-12-17T08:51:55Z"));
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(1));
    }

    @Test
    void overdueLoanCannotBeRenewedButOneDueNowCan() throws Exception {
        long copyId = checkedOutCopy();
        Copy copy = copies.findById(copyId).orElseThrow();

        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(1));
        copies.save(copy);
        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_OVERDUE"));
        assertThat(copies.findById(copyId).orElseThrow().getRenewals()).isZero();

        copy.setDueAt(FixedClockConfig.NOW);
        copies.save(copy);
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(1));
    }

    @Test
    void onlyCheckedOutCopiesCanBeRenewed() throws Exception {
        long available = newCopy();
        mvc.perform(post("/copies/" + available + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));

        long retired = newCopy();
        mvc.perform(post("/copies/" + retired + "/retire")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + retired + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));

        mvc.perform(post("/copies/999999/renew"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/copies/abc/renew"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void returnAfterRenewalKeepsRenewedDueDateInHistory() throws Exception {
        long copyId = checkedOutCopy();
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk());

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dueAt").value("2026-12-31T08:51:55Z"))
                .andExpect(jsonPath("$[0].returnedAt").value("2026-12-03T08:51:55Z"));
        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
    }
}