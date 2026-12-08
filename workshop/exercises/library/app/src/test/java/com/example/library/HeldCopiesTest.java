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
class HeldCopiesTest {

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

    private void checkout(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
    }

    private void reserve(long book, long member) throws Exception {
        mvc.perform(post("/books/" + book + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isCreated());
    }

    @Test
    void listsHeldCopiesBySoonestExpiryAndDropsExpired() throws Exception {
        mvc.perform(get("/copies/held")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

        long b1 = create("/books", "{\"title\":\"First\",\"author\":\"A\"}");
        long b2 = create("/books", "{\"title\":\"Second\",\"author\":\"A\"}");
        long x = create("/members", "{\"name\":\"X\",\"email\":\"hc1@example.com\"}");
        long y = create("/members", "{\"name\":\"Y\",\"email\":\"hc2@example.com\"}");
        long z = create("/members", "{\"name\":\"Z\",\"email\":\"hc3@example.com\"}");
        long c1 = create("/books/" + b1 + "/copies", "");
        long c2 = create("/books/" + b2 + "/copies", "");

        checkout(c2, z);
        checkout(c1, z);
        reserve(b2, y);
        reserve(b1, x);
        mvc.perform(post("/copies/" + c2 + "/return")).andExpect(status().isOk());
        offsetSeconds = 3600;
        mvc.perform(post("/copies/" + c1 + "/return")).andExpect(status().isOk());

        mvc.perform(get("/copies/held")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].copyId").value(c2))
                .andExpect(jsonPath("$[0].bookTitle").value("Second"))
                .andExpect(jsonPath("$[0].memberId").value(y))
                .andExpect(jsonPath("$[0].memberName").value("Y"))
                .andExpect(jsonPath("$[0].holdExpiresAt").isNotEmpty())
                .andExpect(jsonPath("$[1].copyId").value(c1))
                .andExpect(jsonPath("$[1].memberId").value(x));

        offsetSeconds = 3 * 86400 + 1800;
        mvc.perform(get("/copies/held")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].copyId").value(c1));

        offsetSeconds = 10 * 86400;
        mvc.perform(get("/copies/held")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
