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
class MemberSummaryTest {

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

    @Test
    void summaryReflectsLoansAndReservations() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"sum@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        mvc.perform(get("/members/" + member + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.copiesOnLoan").value(0))
                .andExpect(jsonPath("$.loansRemaining").value(5));
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
        long other = create("/members", "{\"name\":\"Bo\",\"email\":\"sum2@example.com\"}");
        create("/books/" + book + "/reservations", "{\"memberId\":" + other + "}");
        mvc.perform(get("/members/" + member + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.copiesOnLoan").value(1))
                .andExpect(jsonPath("$.overdueCopies").value(0))
                .andExpect(jsonPath("$.loansRemaining").value(4));
        mvc.perform(get("/members/" + other + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.reservationsWaiting").value(1))
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void unknownMemberGives404() throws Exception {
        mvc.perform(get("/members/9999/summary")).andExpect(status().isNotFound());
    }
}
