package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class PaymentTest {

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

    // Member with a balance of 0.75 (one-day loan returned four days after checkout).
    private long memberOwing(String email) throws Exception {
        offsetSeconds = 0;
        long member = create("/members", "{\"name\":\"Pat\",\"email\":\"" + email + "\"}");
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":1}")).andExpect(status().isOk());
        offsetSeconds = 4L * 86400 + 5;
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        return member;
    }

    private void pay(long member, String amount, int expected) throws Exception {
        mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}")).andExpect(status().is(expected));
    }

    @Test
    void paymentsReduceBalanceAndAreListedNewestFirst() throws Exception {
        long member = memberOwing("pay1@example.com");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(0.75));

        pay(member, "0.25", 201);
        offsetSeconds += 60;
        pay(member, "0.50", 201);
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(0.0));
        pay(member, "0.01", 409);

        mvc.perform(get("/members/" + member + "/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].amount").value(0.5))
                .andExpect(jsonPath("$[1].amount").value(0.25))
                .andExpect(jsonPath("$[0].memberId").value(member));
    }

    @Test
    void overpaymentIsConflictAndRecordsNothing() throws Exception {
        long member = memberOwing("pay2@example.com");
        mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.76}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));
        mvc.perform(get("/members/" + member + "/payments")).andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(0.75));
        pay(member, "0.75", 201);
    }

    @Test
    void invalidAmountsAreRejected() throws Exception {
        long member = memberOwing("pay3@example.com");
        pay(member, "0", 400);
        pay(member, "-1", 400);
        pay(member, "0.001", 400);
        mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void unknownMemberIs404AndPaymentsCannotBeChanged() throws Exception {
        pay(9999, "1", 404);
        mvc.perform(get("/members/9999/payments")).andExpect(status().isNotFound());
        long member = memberOwing("pay4@example.com");
        pay(member, "0.10", 201);
        mvc.perform(delete("/members/" + member + "/payments/1")).andExpect(status().is4xxClientError());
        mvc.perform(put("/members/" + member + "/payments/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":1}")).andExpect(status().is4xxClientError());
    }
}
