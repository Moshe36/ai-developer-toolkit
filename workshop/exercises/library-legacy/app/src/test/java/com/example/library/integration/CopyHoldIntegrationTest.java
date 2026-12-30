package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class CopyHoldIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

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

    private ResultActions giveBack(long copyId) throws Exception {
        return mvc.perform(post("/copies/" + copyId + "/return"));
    }

    @Test
    void returnedCopyIsHeldForTheFirstWaitingMemberWhoCanThenCheckItOut() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        long borrower = member();
        long first = member();
        long second = member();
        checkout(copyId, borrower).andExpect(status().isOk());
        reserve(bookId, first);
        reserve(bookId, second);

        giveBack(copyId).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.heldForMemberId").value(first))
                .andExpect(jsonPath("$.holdExpiresAt").value("2026-12-06T08:51:55Z"));
        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("HELD"))
                .andExpect(jsonPath("$[0].heldForMemberId").value(first));

        checkout(copyId, second).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_HELD"))
                .andExpect(jsonPath("$.field").value("memberId"));
        checkout(copyId, borrower).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_HELD"));
        giveBack(copyId).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
        mvc.perform(post("/copies/" + copyId + "/retire")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_AVAILABLE"));

        checkout(copyId, first).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.memberId").value(first))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty())
                .andExpect(jsonPath("$.holdExpiresAt").isEmpty());
        mvc.perform(get("/books/" + bookId + "/reservations/" + first)).andExpect(status().isNotFound());
        mvc.perform(get("/books/" + bookId + "/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(second))
                .andExpect(jsonPath("$[0].position").value(1));
    }

    @Test
    void copyIsHeldForTheFirstWaitingMemberThatHasNoCopyYet() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyA = create("/books/" + bookId + "/copies", "{}");
        long copyB = create("/books/" + bookId + "/copies", "{}");
        long borrower = member();
        long first = member();
        long second = member();
        checkout(copyA, borrower).andExpect(status().isOk());
        checkout(copyB, borrower).andExpect(status().isOk());
        reserve(bookId, first);
        reserve(bookId, second);

        giveBack(copyA).andExpect(jsonPath("$.heldForMemberId").value(first));
        giveBack(copyB).andExpect(jsonPath("$.status").value("HELD"))
                .andExpect(jsonPath("$.heldForMemberId").value(second));
    }

    @Test
    void returnedCopyWithoutWaitingMembersIsAvailable() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        checkout(copyId, member()).andExpect(status().isOk());

        giveBack(copyId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty())
                .andExpect(jsonPath("$.holdExpiresAt").isEmpty());
    }

    @Test
    void cancellingTheReservationPassesTheHeldCopyOnOrFreesIt() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        long first = member();
        long second = member();
        checkout(copyId, member()).andExpect(status().isOk());
        reserve(bookId, first);
        reserve(bookId, second);
        giveBack(copyId).andExpect(jsonPath("$.heldForMemberId").value(first));

        mvc.perform(delete("/books/" + bookId + "/reservations/" + first)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].status").value("HELD"))
                .andExpect(jsonPath("$[0].heldForMemberId").value(second))
                .andExpect(jsonPath("$[0].holdExpiresAt").value("2026-12-06T08:51:55Z"));

        mvc.perform(delete("/books/" + bookId + "/reservations/" + second)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].heldForMemberId").isEmpty())
                .andExpect(jsonPath("$[0].holdExpiresAt").isEmpty());
    }

    @Test
    void removingTheMemberReleasesTheCopyHeldForThem() throws Exception {
        long bookId = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        long waiting = member();
        checkout(copyId, member()).andExpect(status().isOk());
        reserve(bookId, waiting);
        giveBack(copyId).andExpect(jsonPath("$.heldForMemberId").value(waiting));

        mvc.perform(delete("/members/" + waiting)).andExpect(status().isNoContent());

        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].heldForMemberId").isEmpty());
    }
}
