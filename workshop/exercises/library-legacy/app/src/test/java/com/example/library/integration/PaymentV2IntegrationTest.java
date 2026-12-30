package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import com.example.library.balance.MemberBalanceService;
import com.example.library.balance.MemberBalanceServiceV2;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
@TestPropertySource(properties = "library.balance.v2-enabled=true")
class PaymentV2IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    MemberBalanceService balanceService;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    @Test
    void paymentsWorkTheSameWithTheV2BalancePath() throws Exception {
        assertThat(balanceService).isInstanceOf(MemberBalanceServiceV2.class);
        long memberId = createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(5)));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.75}")).andExpect(status().isCreated());
        mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.26}")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));

        String member = mvc.perform(get("/members/" + memberId)).andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(member).get("balance").decimalValue()).isEqualByComparingTo(new BigDecimal("0.25"));
        mvc.perform(get("/members/" + memberId + "/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].amount").value(0.75));
    }
}
