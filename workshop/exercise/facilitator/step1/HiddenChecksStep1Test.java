package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.util.UUID;

import com.example.library.shared.clock.FixedClockConfig;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class HiddenChecksStep1Test {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;

    private JsonNode response(MvcResult result, int status) throws Exception {
        assertThat(result.getResponse().getStatus()).as(result.getResponse().getContentAsString()).isEqualTo(status);
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private long create(String path, String json) throws Exception {
        return response(mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json)).andReturn(), 201)
                .get("id").asLong();
    }

    private long member() throws Exception {
        return create("/members", "{\"name\":\"Reader\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private long book() throws Exception {
        return create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
    }

    private long checkedOutCopy(long bookId, long memberId) throws Exception {
        long copyId = create("/books/" + bookId + "/copies", "{}");
        checkout(copyId, memberId);
        return copyId;
    }

    private JsonNode checkout(long copyId, long memberId) throws Exception {
        return response(mvc.perform(post("/copies/{id}/checkout", copyId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andReturn(), 200);
    }

    private void reserve(long bookId, long memberId) throws Exception {
        response(mvc.perform(post("/books/{id}/reservations", bookId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andReturn(), 201);
    }

    private JsonNode giveBack(long copyId) throws Exception {
        return response(mvc.perform(post("/copies/{id}/return", copyId)).andReturn(), 200);
    }

    private void heldFor(JsonNode copy, long memberId) {
        assertThat(copy.get("status").asText()).isEqualTo("HELD");
        assertThat(copy.get("heldForMemberId").asLong()).isEqualTo(memberId);
    }

    @Test
    @Tag("new-behaviour")
    void return_thirdWaitingReaderGetsThirdReturnedCopy() throws Exception {
        long book = book();
        long borrower = member();
        long firstCopy = checkedOutCopy(book, borrower);
        long secondCopy = checkedOutCopy(book, borrower);
        long thirdCopy = checkedOutCopy(book, borrower);
        long first = member();
        long second = member();
        long third = member();
        reserve(book, first);
        reserve(book, second);
        reserve(book, third);

        heldFor(giveBack(firstCopy), first);
        heldFor(giveBack(secondCopy), second);
        heldFor(giveBack(thirdCopy), third);

        assertThat(checkout(thirdCopy, third).get("memberId").asLong()).isEqualTo(third);
        MvcResult result = mvc.perform(get("/books/{book}/reservations/{member}", book, third)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(404);
    }

    @Test
    @Tag("new-behaviour")
    void return_whenAllReadersAlreadyHaveHolds_copyBecomesAvailable() throws Exception {
        long book = book();
        long borrower = member();
        long firstCopy = checkedOutCopy(book, borrower);
        long secondCopy = checkedOutCopy(book, borrower);
        long extraCopy = checkedOutCopy(book, borrower);
        long first = member();
        long second = member();
        reserve(book, first);
        reserve(book, second);

        heldFor(giveBack(firstCopy), first);
        heldFor(giveBack(secondCopy), second);
        JsonNode extra = giveBack(extraCopy);

        assertThat(extra.get("status").asText()).isEqualTo("AVAILABLE");
        assertThat(extra.get("heldForMemberId").isNull()).isTrue();
    }

    @Test
    @Tag("regression")
    void return_withoutReservations_copyBecomesAvailable() throws Exception {
        long copy = checkedOutCopy(book(), member());

        JsonNode result = giveBack(copy);

        assertThat(result.get("status").asText()).isEqualTo("AVAILABLE");
        assertThat(result.get("heldForMemberId").isNull()).isTrue();
    }

    @Test
    @Tag("regression")
    void return_oneWaitingReader_getsTheCopy() throws Exception {
        long book = book();
        long copy = checkedOutCopy(book, member());
        long waiting = member();
        reserve(book, waiting);

        heldFor(giveBack(copy), waiting);
    }

    @Test
    @Tag("regression")
    void return_twoWaitingReaders_getDifferentCopiesInOrder() throws Exception {
        long book = book();
        long borrower = member();
        long firstCopy = checkedOutCopy(book, borrower);
        long secondCopy = checkedOutCopy(book, borrower);
        long first = member();
        long second = member();
        reserve(book, first);
        reserve(book, second);

        heldFor(giveBack(firstCopy), first);
        heldFor(giveBack(secondCopy), second);
    }
}
