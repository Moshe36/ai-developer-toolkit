package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class LostCopyIntegrationTest {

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

    private long newBook() throws Exception {
        return createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
    }

    private long newCopy(long bookId) throws Exception {
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private void checkout(long copyId, long memberId, int loanDays) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":" + loanDays + "}"))
                .andExpect(status().isOk());
    }

    @Test
    void lostCopyIsRetiredAndTheLoanIsClosedAsLost() throws Exception {
        long bookId = newBook();
        long copyId = newCopy(bookId);
        long memberId = newMember();
        checkout(copyId, memberId, 14);

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(copyId))
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.checkedOutAt").isEmpty())
                .andExpect(jsonPath("$.dueAt").isEmpty())
                .andExpect(jsonPath("$.renewals").value(0))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty())
                .andExpect(jsonPath("$.holdExpiresAt").isEmpty());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(memberId))
                .andExpect(jsonPath("$[0].returnedAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$[0].lateFee").value(0.0))
                .andExpect(jsonPath("$[0].lost").value(true))
                .andExpect(jsonPath("$[0].replacementFee").value(15.0));
        mvc.perform(get("/members/" + memberId + "/loans")).andExpect(jsonPath("$[0].lost").value(true))
                .andExpect(jsonPath("$[0].replacementFee").value(15.0));
        mvc.perform(get("/books/" + bookId + "/copies?includeRetired=false")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void ordinaryLoansAreNotFlaggedLost() throws Exception {
        long copyId = newCopy(newBook());
        long memberId = newMember();
        checkout(copyId, memberId, 14);
        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].lost").value(false))
                .andExpect(jsonPath("$[0].replacementFee").isEmpty());
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].lost").value(false))
                .andExpect(jsonPath("$[0].replacementFee").isEmpty());
    }

    @Test
    void memberIsChargedTheReplacementFeeAndPaymentsReduceIt() throws Exception {
        long copyId = newCopy(newBook());
        long memberId = newMember();
        checkout(copyId, memberId, 14);

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk());

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(15.0))
                .andExpect(jsonPath("$.blocked").value(true));
        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":10.50}")).andExpect(status().isCreated());
        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(4.5))
                .andExpect(jsonPath("$.blocked").value(false));
        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":4.51}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));
    }

    @Test
    void lostCopyFreesTheLoanSlotAndStopsBeingOverdue() throws Exception {
        long memberId = newMember();
        long[] copies = new long[6];
        for (int i = 0; i < copies.length; i++) {
            copies[i] = newCopy(newBook());
        }
        checkout(copies[0], memberId, 1);
        for (int i = 1; i < 5; i++) {
            checkout(copies[i], memberId, 14);
        }
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(3)));
        mvc.perform(get("/copies/overdue")).andExpect(jsonPath("$[?(@.copyId == " + copies[0] + ")]").exists());

        mvc.perform(post("/copies/" + copies[0] + "/lost")).andExpect(status().isOk());

        mvc.perform(get("/copies/overdue")).andExpect(jsonPath("$[?(@.copyId == " + copies[0] + ")]").doesNotExist());
        // the 15.00 replacement fee now blocks the member; pay it off, then the freed slot and the overdue block are visible
        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":15.00}")).andExpect(status().isCreated());
        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.blocked").value(false))
                .andExpect(jsonPath("$.balance").value(0.0));
        checkout(copies[5], memberId, 14);
    }

    @Test
    void lostCopyDoesNotGoToTheReservationQueue() throws Exception {
        long bookId = newBook();
        long copyId = newCopy(bookId);
        long borrower = newMember();
        long waiting = newMember();
        checkout(copyId, borrower, 14);
        createId("/books/" + bookId + "/reservations", "{\"memberId\":" + waiting + "}");

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty());

        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].status").value("RETIRED"))
                .andExpect(jsonPath("$[0].heldForMemberId").isEmpty());
        mvc.perform(get("/books/" + bookId + "/reservations/" + waiting)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1));
    }

    @Test
    void lostCopyCanBeCheckedOutByNobodyAndCannotBeReportedAgain() throws Exception {
        long copyId = newCopy(newBook());
        long memberId = newMember();
        checkout(copyId, memberId, 14);
        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk());

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(15.0));
    }

    @Test
    void availableCopyCannotBeReportedLost() throws Exception {
        long copyId = newCopy(newBook());

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"))
                .andExpect(jsonPath("$.field").isEmpty());
    }

    @Test
    void heldCopyCannotBeReportedLost() throws Exception {
        long bookId = newBook();
        long copyId = newCopy(bookId);
        long borrower = newMember();
        long waiting = newMember();
        checkout(copyId, borrower, 14);
        createId("/books/" + bookId + "/reservations", "{\"memberId\":" + waiting + "}");
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"));

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
    }

    @Test
    void unknownCopyIsNotFoundAndBadIdIsInvalidParameter() throws Exception {
        mvc.perform(post("/copies/987654/lost")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/copies/abc/lost")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void borrowerWithLostCopyCanBeRemovedAndTheLoanStays() throws Exception {
        long copyId = newCopy(newBook());
        long memberId = newMember();
        checkout(copyId, memberId, 14);
        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk());

        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].memberId").value(memberId))
                .andExpect(jsonPath("$[0].lost").value(true));
    }
}
