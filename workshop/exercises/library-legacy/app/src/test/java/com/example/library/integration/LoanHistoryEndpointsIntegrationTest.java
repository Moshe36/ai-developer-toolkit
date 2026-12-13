package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import com.example.library.history.LoanHistoryService;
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
class LoanHistoryEndpointsIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    LoanHistoryService history;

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
                .content("{\"memberId\":" + memberId + ",\"loanDays\":14}")).andExpect(status().isOk());
    }

    @Test
    void copyWithoutLoansHasEmptyHistory() throws Exception {
        long copyId = newCopy();

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void openLoanShowsNullReturnedAtThenReturnCompletesTheSameRecord() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].copyId").value(copyId))
                .andExpect(jsonPath("$[0].memberId").value(memberId))
                .andExpect(jsonPath("$[0].checkedOutAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$[0].dueAt").value("2026-12-17T08:51:55Z"))
                .andExpect(jsonPath("$[0].returnedAt").value(org.hamcrest.Matchers.nullValue()));

        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].returnedAt").value("2026-12-03T08:51:55Z"));
    }

    @Test
    void historyIsNewestCheckoutFirstForCopyAndMember() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        long otherCopyId = newCopy();
        Instant t = Instant.parse("2026-10-01T10:00:00Z");
        history.open(copyId, memberId, t, t.plusSeconds(86400));
        history.close(copyId, t.plusSeconds(100));
        history.open(otherCopyId, memberId, t.plusSeconds(5000), t.plusSeconds(90000));
        history.open(copyId, memberId, t.plusSeconds(1000), t.plusSeconds(87400));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].checkedOutAt").value("2026-10-01T10:16:40Z"))
                .andExpect(jsonPath("$[0].returnedAt").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$[1].checkedOutAt").value("2026-10-01T10:00:00Z"))
                .andExpect(jsonPath("$[1].returnedAt").value("2026-10-01T10:01:40Z"));

        mvc.perform(get("/members/" + memberId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].copyId").value(otherCopyId))
                .andExpect(jsonPath("$[1].copyId").value(copyId))
                .andExpect(jsonPath("$[2].copyId").value(copyId))
                .andExpect(jsonPath("$[2].returnedAt").value("2026-10-01T10:01:40Z"));
    }

    @Test
    void retiredCopyHistoryRemainsViewable() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copyId + "/retire")).andExpect(status().isOk());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(memberId));
    }

    @Test
    void removedMembersLoansStayVisibleThroughTheCopy() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(memberId));
        mvc.perform(get("/members/" + memberId + "/loans")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void memberWithoutLoansHasEmptyHistory() throws Exception {
        long memberId = newMember();

        mvc.perform(get("/members/" + memberId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void unknownCopyIsNotFoundAndBadIdIsInvalidParameter() throws Exception {
        mvc.perform(get("/copies/987654/loans")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND")).andExpect(jsonPath("$.field").isEmpty());
        mvc.perform(get("/copies/abc/loans")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
        mvc.perform(get("/members/abc/loans")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void overdueRouteIsNotShadowedByLoansRoutes() throws Exception {
        mvc.perform(get("/copies/overdue")).andExpect(status().isOk());
    }
}
