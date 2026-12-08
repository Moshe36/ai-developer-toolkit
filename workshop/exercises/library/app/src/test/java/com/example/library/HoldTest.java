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
class HoldTest {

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


    private org.springframework.test.web.servlet.ResultActions checkoutAs(long copy, long member) throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}"));
    }

    private void reserve(long book, long member) throws Exception {
        mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isCreated());
    }

    @Test
    void returnedCopyIsHeldForFirstInQueueAndFulfilledOnCheckout() throws Exception {
        long book = create("/books", "{\"title\":\"H\",\"author\":\"A\"}");
        long a = create("/members", "{\"name\":\"A\",\"email\":\"h1@example.com\"}");
        long b = create("/members", "{\"name\":\"B\",\"email\":\"h2@example.com\"}");
        long c = create("/members", "{\"name\":\"C\",\"email\":\"h3@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkoutAs(copy, c).andExpect(status().isOk());
        reserve(book, a);
        reserve(book, b);

        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("HELD")).andExpect(jsonPath("$.heldForMemberId").value(a))
                .andExpect(jsonPath("$.holdExpiresAt").isNotEmpty());
        checkoutAs(copy, b).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COPY_HELD"));
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isConflict());
        mvc.perform(post("/copies/" + copy + "/retire")).andExpect(status().isConflict());

        checkoutAs(copy, a).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.heldForMemberId").isEmpty());
        mvc.perform(get("/books/" + book + "/reservations")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(b)).andExpect(jsonPath("$[0].position").value(1));
    }

    @Test
    void holdExpiresAndPassesToNextThenAvailable() throws Exception {
        long book = create("/books", "{\"title\":\"E\",\"author\":\"A\"}");
        long a = create("/members", "{\"name\":\"A\",\"email\":\"e1@example.com\"}");
        long b = create("/members", "{\"name\":\"B\",\"email\":\"e2@example.com\"}");
        long c = create("/members", "{\"name\":\"C\",\"email\":\"e3@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkoutAs(copy, c).andExpect(status().isOk());
        reserve(book, a);
        reserve(book, b);
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());

        offsetSeconds = 2 * 86400;
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].heldForMemberId").value(a));
        offsetSeconds = 3 * 86400 + 60;
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].status").value("HELD"))
                .andExpect(jsonPath("$[0].heldForMemberId").value(b));
        checkoutAs(copy, a).andExpect(status().isConflict());
        offsetSeconds = 7 * 86400;
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$[0].heldForMemberId").isEmpty());
        mvc.perform(get("/books/" + book + "/reservations")).andExpect(jsonPath("$.length()").value(0));
        checkoutAs(copy, a).andExpect(status().isOk());
        offsetSeconds = 0;
    }

    @Test
    void cancellingHeldReservationPassesCopyOn() throws Exception {
        long book = create("/books", "{\"title\":\"C\",\"author\":\"A\"}");
        long a = create("/members", "{\"name\":\"A\",\"email\":\"c1@example.com\"}");
        long b = create("/members", "{\"name\":\"B\",\"email\":\"c2@example.com\"}");
        long c = create("/members", "{\"name\":\"C\",\"email\":\"c3@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkoutAs(copy, c).andExpect(status().isOk());
        reserve(book, a);
        reserve(book, b);
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/books/" + book + "/reservations/" + a)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].heldForMemberId").value(b));
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/books/" + book + "/reservations/" + b)).andExpect(status().isNoContent());
        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$[0].status").value("AVAILABLE"));
    }
}

