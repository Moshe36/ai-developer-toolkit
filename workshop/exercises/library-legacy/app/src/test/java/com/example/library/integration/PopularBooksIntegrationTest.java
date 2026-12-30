package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Each test works in a year of its own (2031 to 2037) so that loans made by other test classes sharing the context are never in range. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PopularBooksIntegrationTest {

    private static final Instant DAY = Instant.parse("2031-03-10T12:00:00Z");

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @BeforeEach
    void startOnTheDay() {
        clock.set(DAY);
    }

    @AfterEach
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

    private long newBook(String title) throws Exception {
        return createId("/books", "{\"title\":\"" + title + "\",\"author\":\"Author of " + title + "\"}");
    }

    private long newCopy(long bookId) throws Exception {
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    private void giveBack(long copyId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
    }

    private void borrowAndReturn(long copyId, long memberId) throws Exception {
        checkout(copyId, memberId);
        giveBack(copyId);
    }

    @Test
    void ranksBooksByLoansThenTitleAndLeavesOutBooksWithoutLoans() throws Exception {
        long member = newMember();
        long other = newMember();
        long dune = newBook("Dune");
        long duneCopy = newCopy(dune);
        borrowAndReturn(duneCopy, member);
        borrowAndReturn(duneCopy, other);
        checkout(duneCopy, member);
        long zorba = newBook("Zorba");
        borrowAndReturn(newCopy(zorba), member);
        long alpha = newBook("Alpha");
        long alphaCopy = newCopy(alpha);
        borrowAndReturn(alphaCopy, member);
        borrowAndReturn(newCopy(newBook("Never borrowed")), other);
        newCopy(newBook("No loans at all"));
        mvc.perform(post("/books/" + dune + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + other + "}")).andExpect(status().isCreated());

        mvc.perform(get("/books/popular")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[0].bookId").value(dune)).andExpect(jsonPath("$[0].loanCount").value(3))
                .andExpect(jsonPath("$[0].reservationsWaiting").value(1))
                .andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].author").value("Author of Dune"))
                .andExpect(jsonPath("$[1].title").value("Alpha")).andExpect(jsonPath("$[1].loanCount").value(1))
                .andExpect(jsonPath("$[1].reservationsWaiting").value(0))
                .andExpect(jsonPath("$[2].title").value("Never borrowed"))
                .andExpect(jsonPath("$[3].title").value("Zorba"));
    }

    @Test
    void theRangeIsInclusiveOnBothDays() throws Exception {
        clock.set(Instant.parse("2033-03-10T12:00:00Z"));
        long member = newMember();
        long book = newBook("Dune");
        borrowAndReturn(newCopy(book), member);

        mvc.perform(get("/books/popular?start=2033-03-10&end=2033-03-10")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookId").value(book)).andExpect(jsonPath("$[0].loanCount").value(1));
        mvc.perform(get("/books/popular?start=2033-03-09&end=2033-03-10")).andExpect(jsonPath("$[0].bookId").value(book));
        mvc.perform(get("/books/popular?start=2033-03-10&end=2033-03-11")).andExpect(jsonPath("$[0].bookId").value(book));
        mvc.perform(get("/books/popular?start=2033-03-11&end=2033-03-12")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/books/popular?start=2033-03-08&end=2033-03-09")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void theDefaultRangeIsTheThirtyDaysUpToToday() throws Exception {
        clock.set(Instant.parse("2035-03-10T12:00:00Z"));
        long member = newMember();
        long book = newBook("Dune");
        borrowAndReturn(newCopy(book), member);

        clock.set(Instant.parse("2035-04-09T23:00:00Z"));
        mvc.perform(get("/books/popular")).andExpect(jsonPath("$[0].bookId").value(book));
        mvc.perform(get("/books/popular?end=2035-04-09")).andExpect(jsonPath("$[0].bookId").value(book));

        clock.set(Instant.parse("2035-04-10T00:00:00Z"));
        mvc.perform(get("/books/popular")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void errorsUseTheEnvelope() throws Exception {
        mvc.perform(get("/books/popular?start=2031-03-11&end=2031-03-10")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED")).andExpect(jsonPath("$.field").value("start"));
        mvc.perform(get("/books/popular?start=2031-03-10")).andExpect(status().isOk());
        mvc.perform(get("/books/popular?start=not-a-date")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void cancelledReservationsAreNoLongerCounted() throws Exception {
        clock.set(Instant.parse("2037-03-10T12:00:00Z"));
        long member = newMember();
        long waiting = newMember();
        long book = newBook("Dune");
        long copy = newCopy(book);
        checkout(copy, member);
        mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + waiting + "}")).andExpect(status().isCreated());
        mvc.perform(get("/books/popular")).andExpect(jsonPath("$[0].reservationsWaiting").value(1));

        mvc.perform(delete("/books/" + book + "/reservations/" + waiting)).andExpect(status().isNoContent());

        mvc.perform(get("/books/popular")).andExpect(jsonPath("$[0].reservationsWaiting").value(0))
                .andExpect(jsonPath("$[0].loanCount").value(1));
    }
}
