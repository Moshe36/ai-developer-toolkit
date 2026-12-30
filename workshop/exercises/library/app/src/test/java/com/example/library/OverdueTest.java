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
class OverdueTest {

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

    private void checkout(long copy, long member, int days) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}")).andExpect(status().isOk());
    }

    @Test
    void overdueOrderedAndFiltered() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"od@example.com\"}");
        long late5 = create("/books/" + book + "/copies", "");
        long late19 = create("/books/" + book + "/copies", "");
        long onTime = create("/books/" + book + "/copies", "");
        long returned = create("/books/" + book + "/copies", "");
        create("/books/" + book + "/copies", "");
        checkout(late5, member, 14);
        checkout(late19, member, 1);
        checkout(onTime, member, 28);
        checkout(returned, member, 1);
        mvc.perform(post("/copies/" + returned + "/return")).andExpect(status().isOk());

        offsetSeconds = 20L * 86400 + 60;
        mvc.perform(get("/copies/overdue")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].copyId").value(late19))
                .andExpect(jsonPath("$[0].daysOverdue").value(19))
                .andExpect(jsonPath("$[0].bookTitle").value("T"))
                .andExpect(jsonPath("$[0].memberName").value("Al"))
                .andExpect(jsonPath("$[0].dueAt").exists())
                .andExpect(jsonPath("$[1].copyId").value(late5))
                .andExpect(jsonPath("$[1].daysOverdue").value(6));
    }
}
