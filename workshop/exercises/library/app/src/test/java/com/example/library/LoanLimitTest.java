package com.example.library;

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
class LoanLimitTest {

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

    private void checkout(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
    }

    @Test
    void sixthCheckoutFailsUntilACopyIsReturned() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"limit@example.com\"}");
        long other = create("/members", "{\"name\":\"Bo\",\"email\":\"limit2@example.com\"}");
        long[] copy = new long[7];
        for (int i = 0; i < copy.length; i++) {
            copy[i] = create("/books/" + book + "/copies", "");
        }
        for (int i = 0; i < 5; i++) {
            checkout(copy[i], member);
        }

        mvc.perform(post("/copies/" + copy[5] + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"));

        checkout(copy[5], other);

        mvc.perform(post("/copies/" + copy[0] + "/return")).andExpect(status().isOk());
        checkout(copy[6], member);
        mvc.perform(post("/copies/" + copy[0] + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOAN_LIMIT_REACHED"));
    }
}
