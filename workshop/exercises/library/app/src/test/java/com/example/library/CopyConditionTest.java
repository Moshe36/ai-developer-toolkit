package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class CopyConditionTest {

    @Autowired
    private MockMvc mvc;

    private long create(String url, String json) throws Exception {
        var request = post(url);
        if (!json.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        String body = mvc.perform(request).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return Long.parseLong(body.replaceAll(".*?\"id\":(\\d+).*", "$1"));
    }

    private long member(String email) throws Exception {
        return create("/members", "{\"name\":\"Cy\",\"email\":\"" + email + "\"}");
    }

    private long copy() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        return create("/books/" + book + "/copies", "");
    }

    private void checkout(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
    }

    private void giveBack(long copy, String json) throws Exception {
        mvc.perform(post("/copies/" + copy + "/return").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk());
    }

    @Test
    void newCopyIsGoodAndDefaultReturnIsGood() throws Exception {
        long member = member("cond1@example.com");
        long copy = copy();
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$.length()").value(0));
        checkout(copy, member);
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$[0].condition").doesNotExist());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.condition").value("GOOD"));
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$[0].condition").value("GOOD"));

        checkout(copy, member);
        giveBack(copy, "{}");
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$[0].condition").value("GOOD"));
    }

    @Test
    void conditionIsStoredOnLoanAndCopyTakesLastReturn() throws Exception {
        long member = member("cond2@example.com");
        long copy = copy();
        checkout(copy, member);
        giveBack(copy, "{\"condition\":\"WORN\"}");
        checkout(copy, member);
        mvc.perform(post("/copies/" + copy + "/return").contentType(MediaType.APPLICATION_JSON)
                .content("{\"condition\":\"DAMAGED\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.condition").value("DAMAGED"));

        mvc.perform(get("/copies/" + copy + "/loans"))
                .andExpect(jsonPath("$[0].condition").value("DAMAGED"))
                .andExpect(jsonPath("$[1].condition").value("WORN"));

        checkout(copy, member);
        giveBack(copy, "{\"condition\":\"GOOD\"}");
    }

    @Test
    void unknownConditionIsValidationErrorAndChangesNothing() throws Exception {
        long member = member("cond3@example.com");
        long copy = copy();
        checkout(copy, member);
        for (String bad : new String[] { "\"BROKEN\"", "\"good\"", "\"\"" }) {
            mvc.perform(post("/copies/" + copy + "/return").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"condition\":" + bad + "}")).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("condition"));
        }
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$[0].returnedAt").doesNotExist());
    }

    @Test
    void damagedListShowsDamagedCopiesUntilFixedOrRetired() throws Exception {
        long member = member("cond4@example.com");
        long damaged = copy();
        long other = copy();
        long retired = copy();
        checkout(damaged, member);
        giveBack(damaged, "{\"condition\":\"DAMAGED\"}");
        checkout(other, member);
        giveBack(other, "{\"condition\":\"WORN\"}");
        checkout(retired, member);
        giveBack(retired, "{\"condition\":\"DAMAGED\"}");

        mvc.perform(get("/copies/damaged")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(damaged))
                .andExpect(jsonPath("$[1].id").value(retired));

        mvc.perform(post("/copies/" + retired + "/retire")).andExpect(status().isOk());
        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$.length()").value(1));

        checkout(damaged, member);
        giveBack(damaged, "{\"condition\":\"GOOD\"}");
        mvc.perform(get("/copies/damaged")).andExpect(jsonPath("$.length()").value(0));
    }
}
