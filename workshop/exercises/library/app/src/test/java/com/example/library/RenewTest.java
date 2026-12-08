package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class RenewTest {

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        Clock testClock() {
            return new Clock() {
                public java.time.ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                public Clock withZone(java.time.ZoneId zone) {
                    return this;
                }

                public Instant instant() {
                    return Instant.now().plusSeconds(offsetSeconds);
                }
            };
        }
    }

    static volatile long offsetSeconds;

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

    private String checkout(long copy, long member, int days) throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void renewRules() throws Exception {
        offsetSeconds = 0;
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"renew@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");

        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_NOT_CHECKED_OUT"));
        mvc.perform(post("/copies/9999/renew")).andExpect(status().isNotFound());

        Instant due = Instant.parse(JsonPath.read(checkout(copy, member, 7), "$.dueAt"));
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].renewals").value(0));

        String first = mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(1)).andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(java.time.Duration.between(due.plusSeconds(14 * 86400),
                Instant.parse(JsonPath.read(first, "$.dueAt"))).abs().toMillis() < 5);
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$[0].dueAt")
                .value((String) JsonPath.read(first, "$.dueAt")));

        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(2));
        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RENEWAL_LIMIT_REACHED"));

        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(0));
        checkout(copy, member, 7);
        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isOk())
                .andExpect(jsonPath("$.renewals").value(1));
    }

    @Test
    void overdueCannotBeRenewed() throws Exception {
        offsetSeconds = 0;
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Bo\",\"email\":\"renew2@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member, 1);
        offsetSeconds = 2L * 86400;
        try {
            mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("LOAN_OVERDUE"));
        } finally {
            offsetSeconds = 0;
        }
    }
}
