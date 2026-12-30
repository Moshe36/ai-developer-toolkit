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
class LateFeeTest {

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

    private long loanedCopy(long member, int days) throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}")).andExpect(status().isOk());
        return copy;
    }

    private void giveBack(long copy, long afterSeconds) throws Exception {
        offsetSeconds = afterSeconds;
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
    }

    private void expectFee(long copy, String fee) throws Exception {
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lateFee").value(Double.parseDouble(fee)));
    }

    @Test
    void feeIsPerFullDayCappedAndFixed() throws Exception {
        offsetSeconds = 0;
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"fee@example.com\"}");
        long onLoan = loanedCopy(member, 1);
        long early = loanedCopy(member, 1);
        long partial = loanedCopy(member, 1);
        long threeDays = loanedCopy(member, 1);
        long capped = loanedCopy(member, 1);

        mvc.perform(get("/copies/" + onLoan + "/loans")).andExpect(jsonPath("$[0].lateFee").value((Object) null));

        giveBack(early, 3600);
        giveBack(partial, 86400 + 86399);
        giveBack(threeDays, 4L * 86400 + 5);
        giveBack(capped, 200L * 86400);

        expectFee(early, "0");
        expectFee(partial, "0");
        expectFee(threeDays, "0.75");
        expectFee(capped, "10.00");
        offsetSeconds = 200L * 86400;
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(10.75));

        offsetSeconds = 400L * 86400;
        expectFee(threeDays, "0.75");
        mvc.perform(get("/members/" + member + "/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5));
        mvc.perform(get("/copies/" + onLoan + "/loans")).andExpect(jsonPath("$[0].lateFee").value((Object) null));
    }

    @Test
    void balanceIsZeroWithoutFees() throws Exception {
        offsetSeconds = 0;
        long member = create("/members", "{\"name\":\"Cy\",\"email\":\"fee3@example.com\"}");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void exactlyOneDayLateCostsOneQuarter() throws Exception {
        offsetSeconds = 0;
        long member = create("/members", "{\"name\":\"Bo\",\"email\":\"fee2@example.com\"}");
        long copy = loanedCopy(member, 1);
        giveBack(copy, 2L * 86400 + 5);
        expectFee(copy, "0.25");
    }
}
