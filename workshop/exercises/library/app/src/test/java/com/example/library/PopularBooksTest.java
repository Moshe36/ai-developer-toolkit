package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;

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
class PopularBooksTest {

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

    private void loan(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
    }

    @Test
    void ranksByLoansThenTitleWithWaitingReservations() throws Exception {
        long zed = create("/books", "{\"title\":\"Zed\",\"author\":\"A\"}");
        long alpha = create("/books", "{\"title\":\"Alpha\",\"author\":\"A\"}");
        long top = create("/books", "{\"title\":\"Top\",\"author\":\"A\"}");
        create("/books", "{\"title\":\"Unborrowed\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"pop@example.com\"}");
        long waiter = create("/members", "{\"name\":\"Bo\",\"email\":\"pop2@example.com\"}");
        long zedCopy = create("/books/" + zed + "/copies", "");
        long alphaCopy = create("/books/" + alpha + "/copies", "");
        long topCopy = create("/books/" + top + "/copies", "");
        loan(zedCopy, member);
        loan(alphaCopy, member);
        loan(topCopy, member);
        loan(topCopy, member);
        mvc.perform(post("/copies/" + topCopy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
        mvc.perform(post("/books/" + top + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + waiter + "}")).andExpect(status().isCreated());

        mvc.perform(get("/books/popular")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].title").value("Top"))
                .andExpect(jsonPath("$[0].loanCount").value(3))
                .andExpect(jsonPath("$[0].reservationsWaiting").value(1))
                .andExpect(jsonPath("$[1].title").value("Alpha"))
                .andExpect(jsonPath("$[1].loanCount").value(1))
                .andExpect(jsonPath("$[1].reservationsWaiting").value(0))
                .andExpect(jsonPath("$[2].title").value("Zed"));

        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        mvc.perform(get("/books/popular?start=" + today.minusDays(10) + "&end=" + today.minusDays(5)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/books/popular?start=" + today.minusDays(1) + "&end=" + today.plusDays(1)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
    }

    @Test
    void startAfterEndIsRejected() throws Exception {
        mvc.perform(get("/books/popular?start=2026-12-02&end=2026-12-01")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("start"));
        mvc.perform(get("/books/popular?start=nope")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }
}
