package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Assertions;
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
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class MembershipExpiryTest {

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

    private ResultActions checkout(long copy, long member) throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}"));
    }

    private ResultActions reserve(long book, long member) throws Exception {
        return mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}"));
    }

    @Test
    void expiredMemberIsBlockedFromCheckoutAndReservationUntilEdited() throws Exception {
        offsetSeconds = 0;
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        long other = create("/books/" + book + "/copies", "");
        String soon = Instant.now().plusSeconds(3600).toString();
        long member = create("/members",
                "{\"name\":\"Al\",\"email\":\"exp@example.com\",\"expiresAt\":\"" + soon + "\"}");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.blocked").value(false));
        checkout(copy, member).andExpect(status().isOk());

        offsetSeconds = 7200;
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        checkout(other, member).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_EXPIRED"));
        mvc.perform(post("/copies/" + copy + "/renew")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());

        long fullBook = create("/books", "{\"title\":\"U\",\"author\":\"B\"}");
        long only = create("/books/" + fullBook + "/copies", "");
        long holder = create("/members", "{\"name\":\"Cy\",\"email\":\"cy@example.com\"}");
        checkout(only, holder).andExpect(status().isOk());
        reserve(fullBook, member).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBERSHIP_EXPIRED"));

        String future = Instant.now().plusSeconds(86400L * 30).toString();
        mvc.perform(put("/members/" + member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"exp@example.com\",\"expiresAt\":\"" + future + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(false));
        checkout(other, member).andExpect(status().isOk());
        reserve(fullBook, member).andExpect(status().isCreated());
        offsetSeconds = 0;
    }

    @Test
    void expiryDefaultsToOneYearAndMustBeInTheFuture() throws Exception {
        offsetSeconds = 0;
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Al\",\"email\":\"past@example.com\",\"expiresAt\":\"2020-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("expiresAt"));
        long member = create("/members", "{\"name\":\"Bo\",\"email\":\"def@example.com\"}");
        String body = mvc.perform(get("/members/" + member)).andReturn().getResponse().getContentAsString();
        Instant expiry = Instant.parse(body.replaceAll(".*\"expiresAt\":\"([^\"]+)\".*", "$1"));
        Assertions.assertTrue(expiry.isAfter(Instant.now().plusSeconds(364L * 86400)));
        Assertions.assertTrue(expiry.isBefore(Instant.now().plusSeconds(367L * 86400)));
    }
}
