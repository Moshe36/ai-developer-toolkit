package com.example.library.integration;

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

@SpringBootTest(properties = "library.history.v2-enabled=true")
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class LoanHistoryV2FlagIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":14}")).andExpect(status().isOk());
    }

    @Test
    void copyAndMemberHistoryComeBackNewestFirstWithConditionAndFees() throws Exception {
        long memberId = createId("/members",
                "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");

        checkout(copyId, memberId);
        mvc.perform(post("/copies/" + copyId + "/return").contentType(MediaType.APPLICATION_JSON)
                .content("{\"condition\":\"WORN\"}")).andExpect(status().isOk());
        checkout(copyId, memberId);

        for (String path : new String[] { "/copies/" + copyId + "/loans", "/members/" + memberId + "/loans" }) {
            mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].returnedAt").value(org.hamcrest.Matchers.nullValue()))
                    .andExpect(jsonPath("$[0].lateFee").value(org.hamcrest.Matchers.nullValue()))
                    .andExpect(jsonPath("$[0].lost").value(false))
                    .andExpect(jsonPath("$[1].lateFee").value(0.00))
                    .andExpect(jsonPath("$[1].condition").value("WORN"))
                    .andExpect(jsonPath("$[1].replacementFee").value(org.hamcrest.Matchers.nullValue()));
        }
    }

    @Test
    void lostLoanShowsReplacementFee() throws Exception {
        long memberId = createId("/members",
                "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        long bookId = createId("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        checkout(copyId, memberId);
        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lost").value(true)).andExpect(jsonPath("$[0].lateFee").value(0.00))
                .andExpect(jsonPath("$[0].replacementFee").value(15.00));
    }

    @Test
    void unknownCopyAndMemberUseTheNotFoundEnvelope() throws Exception {
        mvc.perform(get("/copies/987654/loans")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/members/987654/loans")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
