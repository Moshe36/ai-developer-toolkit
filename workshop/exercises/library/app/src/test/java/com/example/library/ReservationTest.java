package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class ReservationTest {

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

    private org.springframework.test.web.servlet.ResultActions reserve(long book, long member) throws Exception {
        return mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}"));
    }

    @Test
    void queueRulesAndCancel() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long a = create("/members", "{\"name\":\"A\",\"email\":\"ra@example.com\"}");
        long b = create("/members", "{\"name\":\"B\",\"email\":\"rb@example.com\"}");
        long c = create("/members", "{\"name\":\"C\",\"email\":\"rc@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");

        reserve(book, a).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COPY_AVAILABLE"));

        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + c + "}")).andExpect(status().isOk());

        reserve(book, a).andExpect(status().isCreated()).andExpect(jsonPath("$.position").value(1));
        reserve(book, b).andExpect(status().isCreated()).andExpect(jsonPath("$.position").value(2));
        reserve(book, a).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_RESERVED"));
        mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        reserve(book, 9999).andExpect(status().isNotFound());

        mvc.perform(get("/books/" + book + "/reservations/" + b)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(2));

        mvc.perform(delete("/books/" + book + "/reservations/" + a)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + book + "/reservations/" + b)).andExpect(status().isOk())
                .andExpect(jsonPath("$.position").value(1));
        mvc.perform(get("/books/" + book + "/reservations/" + a)).andExpect(status().isNotFound());
        mvc.perform(delete("/books/" + book + "/reservations/" + a)).andExpect(status().isNotFound());
        mvc.perform(get("/books/" + book + "/reservations")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].memberId").value(b));

        reserve(book, a).andExpect(status().isCreated()).andExpect(jsonPath("$.position").value(2));
    }

    @Test
    void editionHintAndValidation() throws Exception {
        long b1 = create("/books", "{\"title\":\"E\",\"author\":\"X\",\"publicationYear\":2000}");
        long b2 = create("/books", "{\"title\":\"E\",\"author\":\"X\",\"publicationYear\":2010}");
        long other = create("/books", "{\"title\":\"Z\",\"author\":\"X\"}");
        long m = create("/members", "{\"name\":\"M\",\"email\":\"ed@example.com\"}");
        long n = create("/members", "{\"name\":\"N\",\"email\":\"edn@example.com\"}");
        long copy = create("/books/" + b1 + "/copies", "");
        create("/books/" + b2 + "/copies", "");
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + n + "}")).andExpect(status().isOk());

        mvc.perform(post("/books/" + b1 + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + m + ",\"editionBookId\":" + other + "}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/books/" + b1 + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + m + ",\"editionBookId\":" + b2 + "}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.otherEditionAvailable").value(true));
    }}
