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
class FeeBlockTest {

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
    void feesAtLimitBlockCheckoutUntilPaid() throws Exception {
        offsetSeconds = 0;
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"fee@example.com\"}");
        long first = create("/books/" + book + "/copies", "");
        long second = create("/books/" + book + "/copies", "");
        long third = create("/books/" + book + "/copies", "");
        checkout(first, member, 1).andExpect(status().isOk());
        checkout(third, member, 28).andExpect(status().isOk());

        // 20 full days overdue at 0.25/day = 5.00
        offsetSeconds = 21L * 86400;
        mvc.perform(post("/copies/" + first + "/return")).andExpect(status().isOk());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(5.00))
                .andExpect(jsonPath("$.blocked").value(true));
        checkout(second, member, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_FEE_LIMIT_REACHED"));
        mvc.perform(post("/copies/" + third + "/return")).andExpect(status().isOk());

        mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.01}")).andExpect(status().isCreated());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(false));
        checkout(second, member, 5).andExpect(status().isOk());
        offsetSeconds = 0;
    }
}
