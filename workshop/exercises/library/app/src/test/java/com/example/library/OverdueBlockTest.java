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

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class OverdueBlockTest {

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

    private org.springframework.test.web.servlet.ResultActions checkout(long copy, long member, int days)
            throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}"));
    }

    @Test
    void overdueMemberIsBlockedUntilReturn() throws Exception {
        offsetSeconds = 0;
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"block@example.com\"}");
        long late = create("/books/" + book + "/copies", "");
        long onTime = create("/books/" + book + "/copies", "");
        long next = create("/books/" + book + "/copies", "");
        checkout(late, member, 1).andExpect(status().isOk());
        checkout(onTime, member, 28).andExpect(status().isOk());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(false));

        offsetSeconds = 2L * 86400;
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        checkout(next, member, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_HAS_OVERDUE_COPIES"));

        mvc.perform(post("/copies/" + late + "/return")).andExpect(status().isOk());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(false));
        checkout(next, member, 5).andExpect(status().isOk());
        offsetSeconds = 0;
    }
}
