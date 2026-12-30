package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class DueDateTest {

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

    private ResultActions checkout(long copy, String json) throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private long days(ResultActions result) throws Exception {
        String body = result.andReturn().getResponse().getContentAsString();
        Instant out = Instant.parse(JsonPath.read(body, "$.checkedOutAt"));
        Instant due = Instant.parse(JsonPath.read(body, "$.dueAt"));
        return Duration.between(out, due).toDays();
    }

    @Test
    void dueDates() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"due@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");

        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].dueAt").value(org.hamcrest.Matchers.nullValue()));

        assertEquals(14, days(checkout(copy, "{\"memberId\":" + member + "}").andExpect(status().isOk())));
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value(org.hamcrest.Matchers.nullValue()));

        assertEquals(1, days(checkout(copy, "{\"memberId\":" + member + ",\"loanDays\":1}").andExpect(status().isOk())));
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        assertEquals(28, days(checkout(copy, "{\"memberId\":" + member + ",\"loanDays\":28}").andExpect(status().isOk())));
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].dueAt").exists());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());

        for (String bad : new String[] { "0", "29", "-3" }) {
            checkout(copy, "{\"memberId\":" + member + ",\"loanDays\":" + bad + "}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("loanDays"));
        }
        mvc.perform(get("/books/" + book + "/copies"))
                .andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }
}
