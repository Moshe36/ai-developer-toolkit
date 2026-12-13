package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class MembershipExpiryIntegrationTest {

    private static final String WITHIN_A_YEAR = "2027-06-01T00:00:00Z";
    private static final String AFTER_THE_YEAR = "2027-12-04T00:00:00Z";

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

    private ResultActions postMember(String extra) throws Exception {
        return mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"" + extra + "}"));
    }

    private long memberId(String extra) throws Exception {
        String body = postMember(extra).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long lastBookId;

    private long copyId() throws Exception {
        String book = mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")).andReturn().getResponse()
                .getContentAsString();
        lastBookId = mapper.readTree(book).get("id").asLong();
        String copy = mvc.perform(post("/books/" + lastBookId + "/copies"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(copy).get("id").asLong();
    }

    private ResultActions checkout(long copyId, long memberId) throws Exception {
        return mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}"));
    }

    @Test
    void expiryDefaultsToOneYearAfterCreation() throws Exception {
        postMember("").andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresAt").value("2027-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.blocked").value(false));
    }

    @Test
    void expiryCanBeGivenOnCreateAndIsShownEverywhere() throws Exception {
        long id = memberId(",\"expiresAt\":\"" + WITHIN_A_YEAR + "\"");

        mvc.perform(get("/members/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.expiresAt").value(WITHIN_A_YEAR));
        mvc.perform(get("/members")).andExpect(status().isOk());
    }

    @Test
    void expiryMustBeInTheFutureAndReadable() throws Exception {
        postMember(",\"expiresAt\":\"2026-12-03T08:51:55Z\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("expiresAt"));
        postMember(",\"expiresAt\":\"2020-01-01T00:00:00Z\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("expiresAt"));
        postMember(",\"expiresAt\":\"next year\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("expiresAt"));
    }

    @Test
    void expiredMemberIsBlockedAndCannotCheckOut() throws Exception {
        long member = memberId(",\"expiresAt\":\"" + WITHIN_A_YEAR + "\"");
        long copy = copyId();
        clock.set(java.time.Instant.parse(AFTER_THE_YEAR));

        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        checkout(copy, member).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_EXPIRED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    @Test
    void expiredMemberCannotReserveButStillReturns() throws Exception {
        long member = memberId(",\"expiresAt\":\"2026-12-10T00:00:00Z\"");
        long copy = copyId();
        checkout(copy, member).andExpect(status().isOk());
        clock.set(java.time.Instant.parse("2026-12-11T00:00:00Z"));

        mvc.perform(post("/books/" + lastBookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_EXPIRED"))
                .andExpect(jsonPath("$.field").value("memberId"));
        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void editingWithAFutureExpiryReactivatesTheMember() throws Exception {
        long member = memberId(",\"expiresAt\":\"" + WITHIN_A_YEAR + "\"");
        long copy = copyId();
        clock.set(java.time.Instant.parse(AFTER_THE_YEAR));
        checkout(copy, member).andExpect(status().isConflict());

        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID()
                        + "@example.com\",\"expiresAt\":\"2028-12-03T00:00:00Z\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiresAt").value("2028-12-03T00:00:00Z"))
                .andExpect(jsonPath("$.blocked").value(false));
        checkout(copy, member).andExpect(status().isOk());
    }

    @Test
    void editWithoutExpiryKeepsItAndAPastExpiryIsRefused() throws Exception {
        long member = memberId(",\"expiresAt\":\"" + WITHIN_A_YEAR + "\"");
        String email = UUID.randomUUID() + "@example.com";

        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada L.\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.expiresAt").value(WITHIN_A_YEAR));
        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada L.\",\"email\":\"" + email + "\",\"expiresAt\":\"2026-12-03T08:51:55Z\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("expiresAt"));
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.expiresAt").value(WITHIN_A_YEAR));
    }

}
