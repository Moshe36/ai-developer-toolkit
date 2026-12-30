package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.example.library.domain.Copy;

import org.junit.jupiter.api.Test;

class RenewBaseClassIntegrationTest extends AbstractRenewalIntegrationTestBase {

    @Test
    void twoRenewalsPushDueDateAndLoanRecordTwentyEightDays() throws Exception {
        long copyId = createCheckedOutCopy();

        renewOk(copyId);
        renewOk(copyId);

        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].dueAt").value("2027-01-14T08:51:55Z"))
                .andExpect(jsonPath("$[0].returnedAt").isEmpty());
        Copy stored = copyRepository.findById(copyId).orElseThrow();
        assertThat(stored.getRenewals()).isEqualTo(2);
        assertThat(stored.getDueAt()).isEqualTo(Instant.parse("2027-01-14T08:51:55Z"));
    }

    @Test
    void thirdRenewalGivesLimitErrorEnvelopeAndChangesNothing() throws Exception {
        long copyId = createCheckedOutCopy();
        renewOk(copyId);
        renewOk(copyId);

        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RENEWAL_LIMIT_REACHED"))
                .andExpect(jsonPath("$.message").isNotEmpty())
                .andExpect(jsonPath("$.field").isEmpty());

        assertThat(copyRepository.findById(copyId).orElseThrow().getRenewals()).isEqualTo(2);
        mvc.perform(get("/copies/" + copyId + "/loans"))
                .andExpect(jsonPath("$[0].dueAt").value("2027-01-14T08:51:55Z"));
    }

    @Test
    void overdueRefusedAtOneSecondPastDueAndAllowedWhenDueNow() throws Exception {
        long copyId = createCheckedOutCopy();
        Copy copy = copyRepository.findById(copyId).orElseThrow();

        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(1));
        copyRepository.save(copy);
        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_OVERDUE"));
        assertThat(copyRepository.findById(copyId).orElseThrow().getRenewals()).isZero();

        copy.setDueAt(FixedClockConfig.NOW);
        copyRepository.save(copy);
        mvc.perform(post("/copies/" + copyId + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(1))
                .andExpect(jsonPath("$.dueAt").value("2026-12-17T08:51:55Z"));
    }

    @Test
    void availableRetiredAndUnknownCopiesCannotBeRenewed() throws Exception {
        long available = createAvailableCopy();
        mvc.perform(post("/copies/" + available + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));

        long retired = createAvailableCopy();
        mvc.perform(post("/copies/" + retired + "/retire")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + retired + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));

        mvc.perform(post("/copies/987654/renew"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
