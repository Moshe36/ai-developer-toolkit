package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import com.example.library.lending.DisabledFeeBlockRule;
import com.example.library.lending.MemberFeeBlockRule;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = "library.lending.fee-limit.enabled=false")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class MemberFeeBlockDisabledIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    MemberFeeBlockRule rule;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long newCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        return createId("/books/" + bookId + "/copies", "{}");
    }

    @Test
    void aHighBalanceDoesNotBlockWhileTheFeeLimitIsSwitchedOff() throws Exception {
        clock.set(FixedClockConfig.NOW);
        assertThat(rule).isInstanceOf(DisabledFeeBlockRule.class);
        long memberId = createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        long copyId = newCopy();
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(30)));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(get("/members/" + memberId)).andExpect(jsonPath("$.balance").value(7.25))
                .andExpect(jsonPath("$.blocked").value(false));
        mvc.perform(post("/copies/" + newCopy() + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW);
    }
}
