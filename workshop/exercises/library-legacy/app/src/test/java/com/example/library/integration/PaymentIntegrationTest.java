package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import com.example.library.payment.PaymentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PaymentIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    PaymentRepository payments;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    private long newMember() throws Exception {
        return createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    /** A member with a 1.00 fee: one copy checked out for a day and returned five days later. */
    private long memberOwingOneUnit() throws Exception {
        long memberId = newMember();
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(5)));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        return memberId;
    }

    private ResultActions pay(long memberId, String json) throws Exception {
        return mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private BigDecimal balanceOf(long memberId) throws Exception {
        String body = mvc.perform(get("/members/" + memberId)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        return mapper.readTree(body).get("balance").decimalValue();
    }

    @Test
    void paymentReducesTheBalanceAndCarriesTheClockTime() throws Exception {
        long memberId = memberOwingOneUnit();

        pay(memberId, "{\"amount\":0.75}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.memberId").value(memberId))
                .andExpect(jsonPath("$.amount").value(0.75))
                .andExpect(jsonPath("$.paidAt").value(FixedClockConfig.NOW.plus(Duration.ofDays(5)).toString()));

        assertThat(balanceOf(memberId)).isEqualByComparingTo("0.25");
    }

    @Test
    void severalPaymentsCanSettleTheBalanceButNotExceedIt() throws Exception {
        long memberId = memberOwingOneUnit();

        pay(memberId, "{\"amount\":0.40}").andExpect(status().isCreated());
        pay(memberId, "{\"amount\":0.60}").andExpect(status().isCreated());
        assertThat(balanceOf(memberId)).isEqualByComparingTo("0.00");

        pay(memberId, "{\"amount\":0.01}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"))
                .andExpect(jsonPath("$.field").value("amount"));
        assertThat(payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId)).hasSize(2);
    }

    @Test
    void overpaymentIsRejectedAndLeavesTheBalanceAlone() throws Exception {
        long memberId = memberOwingOneUnit();

        pay(memberId, "{\"amount\":1.01}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));

        assertThat(balanceOf(memberId)).isEqualByComparingTo("1.00");
        assertThat(payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId)).isEmpty();
    }

    @Test
    void memberWithoutFeesCannotPayAnything() throws Exception {
        long memberId = newMember();

        pay(memberId, "{\"amount\":0.01}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));
    }

    @Test
    void invalidAmountsAreValidationErrors() throws Exception {
        long memberId = memberOwingOneUnit();

        for (String body : new String[] { "{}", "{\"amount\":0}", "{\"amount\":-0.5}", "{\"amount\":0.505}" }) {
            pay(memberId, body).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("amount"));
        }
        assertThat(balanceOf(memberId)).isEqualByComparingTo("1.00");
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        pay(987654L, "{\"amount\":1}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void paymentsCannotBeEditedOrDeleted() throws Exception {
        long memberId = memberOwingOneUnit();
        pay(memberId, "{\"amount\":0.50}").andExpect(status().isCreated());

        mvc.perform(delete("/members/" + memberId + "/payments/1")).andExpect(status().isNotFound());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/members/" + memberId
                + "/payments/1").contentType(MediaType.APPLICATION_JSON).content("{\"amount\":0.10}"))
                .andExpect(status().isNotFound());
        assertThat(balanceOf(memberId)).isEqualByComparingTo("0.50");
    }

    @Test
    void paymentsSurviveRemovingTheMember() throws Exception {
        long memberId = memberOwingOneUnit();
        pay(memberId, "{\"amount\":1.00}").andExpect(status().isCreated());

        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());

        assertThat(payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId)).hasSize(1);
    }

    @Test
    void paymentsAreListedNewestFirstAndOnlyForTheMember() throws Exception {
        long memberId = memberOwingOneUnit();
        clock.set(FixedClockConfig.NOW);
        long other = memberOwingOneUnit();
        pay(memberId, "{\"amount\":0.10}").andExpect(status().isCreated());
        clock.set(clock.instant().plus(Duration.ofHours(1)));
        pay(memberId, "{\"amount\":0.20}").andExpect(status().isCreated());
        pay(other, "{\"amount\":0.30}").andExpect(status().isCreated());
        clock.set(clock.instant().minus(Duration.ofHours(2)));
        pay(memberId, "{\"amount\":0.05}").andExpect(status().isCreated());

        String body = mvc.perform(get("/members/" + memberId + "/payments")).andExpect(status().isOk()).andReturn()
                .getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode list = mapper.readTree(body);

        assertThat(list).hasSize(3);
        assertThat(list.get(0).get("amount").decimalValue()).isEqualByComparingTo("0.20");
        assertThat(list.get(1).get("amount").decimalValue()).isEqualByComparingTo("0.10");
        assertThat(list.get(2).get("amount").decimalValue()).isEqualByComparingTo("0.05");
        for (com.fasterxml.jackson.databind.JsonNode payment : list) {
            assertThat(payment.get("memberId").asLong()).isEqualTo(memberId);
        }
    }

    @Test
    void paymentsRecordedAtTheSameTimeListNewestIdFirst() throws Exception {
        long memberId = memberOwingOneUnit();
        pay(memberId, "{\"amount\":0.10}").andExpect(status().isCreated());
        pay(memberId, "{\"amount\":0.20}").andExpect(status().isCreated());

        mvc.perform(get("/members/" + memberId + "/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].amount").value(0.20)).andExpect(jsonPath("$[1].amount").value(0.10));
    }

    @Test
    void memberWithoutPaymentsHasAnEmptyList() throws Exception {
        long memberId = newMember();

        mvc.perform(get("/members/" + memberId + "/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listingForAnUnknownMemberIsNotFound() throws Exception {
        mvc.perform(get("/members/987654/payments")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void removedMembersPaymentsStayInTheLedgerButTheListIsNotFound() throws Exception {
        long memberId = memberOwingOneUnit();
        pay(memberId, "{\"amount\":0.10}").andExpect(status().isCreated());
        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());

        mvc.perform(get("/members/" + memberId + "/payments")).andExpect(status().isNotFound());
        assertThat(payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId)).hasSize(1);
    }
}
