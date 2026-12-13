package com.example.library.integration;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class DamagedCopiesIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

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

    private void checkout(long copyId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}")).andExpect(status().isOk());
    }

    private void giveBack(long copyId, String condition) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/return").contentType(MediaType.APPLICATION_JSON)
                .content("{\"condition\":\"" + condition + "\"}")).andExpect(status().isOk());
    }

    private long damagedCopy() throws Exception {
        long copyId = newCopy();
        checkout(copyId);
        giveBack(copyId, "DAMAGED");
        return copyId;
    }

    @Test
    void damagedCopyIsListedAsACopyObject() throws Exception {
        long copyId = damagedCopy();

        mvc.perform(get("/copies/damaged")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + copyId + ")].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[?(@.id == " + copyId + ")].condition").value("DAMAGED"))
                .andExpect(jsonPath("$[?(@.id == " + copyId + ")].heldForMemberId").value(
                        org.hamcrest.Matchers.contains((Object) null)));
    }

    @Test
    void wornAndGoodCopiesAreNotListed() throws Exception {
        long worn = newCopy();
        checkout(worn);
        giveBack(worn, "WORN");
        long good = newCopy();
        checkout(good);
        giveBack(good, "GOOD");

        mvc.perform(get("/copies/damaged")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) worn))))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) good))));
    }

    @Test
    void laterReturnWithAnotherConditionRemovesTheCopy() throws Exception {
        long copyId = damagedCopy();
        checkout(copyId);
        giveBack(copyId, "GOOD");

        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$[*].id", not(hasItem((int) copyId))));
    }

    @Test
    void retiredCopiesAreLeftOut() throws Exception {
        long copyId = damagedCopy();
        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$[*].id", hasItem((int) copyId)));

        mvc.perform(post("/copies/" + copyId + "/retire")).andExpect(status().isOk());

        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$[*].id", not(hasItem((int) copyId))));
    }

    @Test
    void listIsOrderedByCopyId() throws Exception {
        long first = damagedCopy();
        long second = damagedCopy();

        String body = mvc.perform(get("/copies/damaged")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        java.util.List<Long> ids = new java.util.ArrayList<>();
        mapper.readTree(body).forEach(n -> ids.add(n.get("id").asLong()));
        org.assertj.core.api.Assertions.assertThat(ids).isSorted().contains(first, second);
    }

    @Test
    void damagedCopyOnLoanStillShowsItsCurrentCondition() throws Exception {
        long copyId = damagedCopy();
        checkout(copyId);

        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$[?(@.id == " + copyId + ")].status")
                .value("CHECKED_OUT"));
    }
}