package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class MemberTypeTest {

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

    private void checkout(long copy, long member, int expected) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().is(expected));
    }

    @Test
    void typeDefaultsToStandardAndIsShown() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"mt1@example.com\"}")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("STANDARD"));
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Bo\",\"email\":\"mt2@example.com\",\"type\":\"STAFF\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("STAFF"));
    }

    @Test
    void unknownTypeIsRejected() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"mt3@example.com\",\"type\":\"VIP\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("type"));
    }

    @Test
    void editWithoutTypeResetsToStandard() throws Exception {
        long id = create("/members", "{\"name\":\"Al\",\"email\":\"mt4@example.com\",\"type\":\"SENIOR\"}");
        mvc.perform(put("/members/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"mt4@example.com\"}")).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("STANDARD"));
        mvc.perform(get("/members/" + id)).andExpect(jsonPath("$.type").value("STANDARD"));
    }

    @Test
    void limitsFollowTypeAndLoweringKeepsOpenLoans() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"mt5@example.com\",\"type\":\"SENIOR\"}");
        long[] copy = new long[10];
        for (int i = 0; i < copy.length; i++) {
            copy[i] = create("/books/" + book + "/copies", "");
        }
        for (int i = 0; i < 8; i++) {
            checkout(copy[i], member, 200);
        }
        checkout(copy[8], member, 409);
        mvc.perform(get("/members/" + member + "/summary")).andExpect(jsonPath("$.loansRemaining").value(0));

        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"mt5@example.com\",\"type\":\"STAFF\"}"))
                .andExpect(status().isOk());
        checkout(copy[8], member, 200);
        mvc.perform(get("/members/" + member + "/summary")).andExpect(jsonPath("$.loansRemaining").value(3));

        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"mt5@example.com\"}")).andExpect(status().isOk());
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$.length()").value(9));
        checkout(copy[9], member, 409);
    }
}
