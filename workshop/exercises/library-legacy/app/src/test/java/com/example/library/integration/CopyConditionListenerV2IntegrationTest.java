package com.example.library.integration;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.library.lending.ReturnProcessor;
import com.example.library.lending.ReturnProcessorV2;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
@TestPropertySource(properties = { "library.condition.v2-enabled=true", "library.condition.mapper-v2-enabled=true",
        "library.condition.processor-v2-enabled=true", "library.condition.listener-v2-enabled=true" })
class CopyConditionListenerV2IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    ApplicationContext context;

    @Test
    void theWholeV2PathIsActive() {
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(ReturnProcessorV2.class)).hasSize(1);
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(ReturnProcessor.class)).isEmpty();
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(com.example.library.event.ConditionIntegrityListenerV2.class)).hasSize(1);
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(com.example.library.event.ConditionIntegrityListener.class)).hasSize(1);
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

    private long checkedOutCopy(long bookId) throws Exception {
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}")).andExpect(status().isOk());
        return copyId;
    }

    private ResultActions giveBack(long copyId, String body) throws Exception {
        if (body == null) {
            return mvc.perform(post("/copies/" + copyId + "/return"));
        }
        return mvc.perform(post("/copies/" + copyId + "/return").contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    @Test
    void newCopyIsGood() throws Exception {
        long bookId = newBook();

        mvc.perform(post("/books/" + bookId + "/copies")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.condition").value("GOOD"));
    }

    @Test
    void returnWithoutBodyIsGoodOnCopyAndLoan() throws Exception {
        long copyId = checkedOutCopy(newBook());

        giveBack(copyId, null).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.condition").value("GOOD"));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].condition").value("GOOD"));
    }

    @Test
    void returnWithEmptyObjectOrNullConditionIsGood() throws Exception {
        long first = checkedOutCopy(newBook());
        long second = checkedOutCopy(newBook());

        giveBack(first, "{}").andExpect(status().isOk()).andExpect(jsonPath("$.condition").value("GOOD"));
        giveBack(second, "{\"condition\":null}").andExpect(status().isOk())
                .andExpect(jsonPath("$.condition").value("GOOD"));
    }

    @Test
    void wornReturnIsStoredOnLoanAndCopy() throws Exception {
        long bookId = newBook();
        long copyId = checkedOutCopy(bookId);

        giveBack(copyId, "{\"condition\":\"WORN\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.condition").value("WORN"));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].condition").value("WORN"));
        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].condition").value("WORN"));
    }

    @Test
    void damagedReturnDoesNotRetireTheCopy() throws Exception {
        long copyId = checkedOutCopy(newBook());

        giveBack(copyId, "{\"condition\":\"DAMAGED\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.condition").value("DAMAGED"));
    }

    @Test
    void copyConditionFollowsTheLastReturnWhileEarlierLoansKeepTheirs() throws Exception {
        long bookId = newBook();
        long copyId = checkedOutCopy(bookId);
        giveBack(copyId, "{\"condition\":\"DAMAGED\"}").andExpect(status().isOk());
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + newMember() + "}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.condition").value("DAMAGED"));
        giveBack(copyId, "{\"condition\":\"GOOD\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.condition").value("GOOD"));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].condition").value("GOOD"))
                .andExpect(jsonPath("$[1].condition").value("DAMAGED"));
    }

    @Test
    void conditionIsNullWhileOnLoan() throws Exception {
        long copyId = checkedOutCopy(newBook());

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].condition").value(nullValue()));
    }

    @Test
    void lostLoanHasNoConditionAndTheCopyKeepsItsLastOne() throws Exception {
        long copyId = checkedOutCopy(newBook());

        mvc.perform(post("/copies/" + copyId + "/lost")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED")).andExpect(jsonPath("$.condition").value("GOOD"));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].lost").value(true))
                .andExpect(jsonPath("$[0].condition").value(nullValue()));
    }

    @Test
    void unknownConditionIsRejectedAndNothingChanges() throws Exception {
        long copyId = checkedOutCopy(newBook());

        giveBack(copyId, "{\"condition\":\"BROKEN\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("condition"))
                .andExpect(jsonPath("$.message").value("Field 'condition' must be one of GOOD, WORN, DAMAGED."));

        mvc.perform(get("/copies/" + copyId + "/loans")).andExpect(jsonPath("$[0].returnedAt").value(nullValue()));
        giveBack(copyId, "{\"condition\":\"worn\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("condition"));
        giveBack(copyId, "{\"condition\":\"\"}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("condition"));
        giveBack(copyId, "{\"condition\":\"WORN\"}").andExpect(status().isOk());
    }

    @Test
    void conditionAppearsOnEveryCopyResponse() throws Exception {
        long bookId = newBook();
        long copyId = checkedOutCopy(bookId);

        mvc.perform(get("/books/" + bookId + "/copies")).andExpect(jsonPath("$[0].condition").value("GOOD"));
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(jsonPath("$.condition").value("GOOD"));
    }

    @Test
    void malformedBodyIsStillMalformedRequest() throws Exception {
        long copyId = checkedOutCopy(newBook());

        giveBack(copyId, "{not json").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }
}