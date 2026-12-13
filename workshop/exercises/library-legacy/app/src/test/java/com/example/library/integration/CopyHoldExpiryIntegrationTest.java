package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import com.example.library.hold.HoldExpiryService;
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
class CopyHoldExpiryIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    HoldExpiryService expiry;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long create(String path, String body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private long member() throws Exception {
        return create("/members", "{\"name\":\"M\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private ResultActions checkout(long copyId, long memberId) throws Exception {
        return mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"));
    }

    private void reserve(long bookId, long memberId) throws Exception {
        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isCreated());
    }

    /** One book with one copy that was borrowed and returned while {@code waiting} members were queued in order. */
    private long[] heldCopy(long... waiting) throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        checkout(copyId, member()).andExpect(status().isOk());
        for (long memberId : waiting) {
            reserve(bookId, memberId);
        }
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.heldForMemberId").value(waiting[0]));
        return new long[] { bookId, copyId };
    }

    @Test
    void holdIsStillValidJustBeforeItEnds() throws Exception {
        long first = member();
        long[] ids = heldCopy(first, member());

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(3)).minusSeconds(1));

        mvc.perform(get("/books/" + ids[0] + "/copies")).andExpect(jsonPath("$[0].status").value("HELD"))
                .andExpect(jsonPath("$[0].heldForMemberId").value(first));
        mvc.perform(get("/books/" + ids[0] + "/reservations/" + first)).andExpect(status().isOk());
    }

    @Test
    void expiredHoldGoesToTheNextMemberInTheQueue() throws Exception {
        long first = member();
        long second = member();
        long[] ids = heldCopy(first, second);

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(4)));

        mvc.perform(get("/books/" + ids[0] + "/copies")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("HELD"))
                .andExpect(jsonPath("$[0].heldForMemberId").value(second))
                .andExpect(jsonPath("$[0].holdExpiresAt").value("2026-12-10T08:51:55Z"));
        mvc.perform(get("/books/" + ids[0] + "/reservations/" + first)).andExpect(status().isNotFound());
        mvc.perform(get("/books/" + ids[0] + "/reservations")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(second)).andExpect(jsonPath("$[0].position").value(1));
        checkout(ids[1], first).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COPY_HELD"))
                .andExpect(jsonPath("$.field").value("memberId"));
        checkout(ids[1], second).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CHECKED_OUT"));
    }

    @Test
    void expiredHoldWithNobodyWaitingMakesTheCopyAvailable() throws Exception {
        long first = member();
        long[] ids = heldCopy(first);

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(3)));

        mvc.perform(post("/books/" + ids[0] + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member() + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_AVAILABLE"));
        mvc.perform(get("/books/" + ids[0] + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].heldForMemberId").isEmpty())
                .andExpect(jsonPath("$[0].holdExpiresAt").isEmpty());
        mvc.perform(delete("/books/" + ids[0] + "/reservations/" + first)).andExpect(status().isNotFound());
    }

    @Test
    void expiredHolderMayCheckOutTheFreedCopyLikeAnyoneElse() throws Exception {
        long first = member();
        long[] ids = heldCopy(first);

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(5)));

        checkout(ids[1], first).andExpect(status().isOk()).andExpect(jsonPath("$.memberId").value(first))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty());
    }

    @Test
    void expiryServiceEndsEveryDueHoldOnce() throws Exception {
        long[] a = heldCopy(member());
        long[] b = heldCopy(member());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(3)));

        assertThat(expiry.expireDueHolds(clock.instant())).isGreaterThanOrEqualTo(2);
        assertThat(expiry.expireDueHolds(clock.instant())).isZero();
        mvc.perform(get("/books/" + a[0] + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"));
        mvc.perform(get("/books/" + b[0] + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }
}
