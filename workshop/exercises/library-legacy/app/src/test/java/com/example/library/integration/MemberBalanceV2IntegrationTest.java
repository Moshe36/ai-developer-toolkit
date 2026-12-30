package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import com.example.library.domain.Loan;
import com.example.library.domain.Payment;
import com.example.library.payment.PaymentRepository;
import com.example.library.repository.LoanRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
class MemberBalanceV2IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    LoanRepository loans;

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

    private long newCopy() throws Exception {
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        return createId("/books/" + bookId + "/copies", "{}");
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}")).andExpect(status().isOk());
    }

    private void returnAfter(long copyId, Duration sinceNow) throws Exception {
        clock.set(FixedClockConfig.NOW.plus(sinceNow));
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
    }

    private BigDecimal balanceOf(long memberId) throws Exception {
        String body = mvc.perform(get("/members/" + memberId)).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertThat(body).contains("\"balance\":");
        return mapper.readTree(body).get("balance").decimalValue();
    }

    @Test
    void newMemberHasZeroBalanceInEveryResponse() throws Exception {
        String body = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode created = mapper.readTree(body);

        assertThat(created.get("balance").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(balanceOf(created.get("id").asLong())).isEqualByComparingTo("0.00");
    }

    @Test
    void balanceSumsTheFeesOfAllReturnedLoansAndIgnoresLoansOnLoan() throws Exception {
        long memberId = newMember();
        long first = newCopy();
        long second = newCopy();
        long third = newCopy();
        checkout(first, memberId);
        checkout(second, memberId);
        returnAfter(first, Duration.ofDays(5));
        returnAfter(second, Duration.ofDays(3));
        clock.set(FixedClockConfig.NOW);
        checkout(third, memberId);

        assertThat(balanceOf(memberId)).isEqualByComparingTo("1.50");
    }

    @Test
    void balanceIsNotAffectedByOtherMembers() throws Exception {
        long ada = newMember();
        long grace = newMember();
        long copyId = newCopy();
        checkout(copyId, ada);
        returnAfter(copyId, Duration.ofDays(5));

        assertThat(balanceOf(ada)).isEqualByComparingTo("1.00");
        assertThat(balanceOf(grace)).isEqualByComparingTo("0.00");
    }

    @Test
    void listedMembersCarryTheirBalance() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);
        returnAfter(copyId, Duration.ofDays(5));

        String body = mvc.perform(get("/members")).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        for (JsonNode member : mapper.readTree(body)) {
            if (member.get("id").asLong() == memberId) {
                assertThat(member.get("balance").decimalValue()).isEqualByComparingTo("1.00");
            }
        }
    }

    @Test
    void removedMemberKeepsLoanFeesButHasNoBalance() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);
        returnAfter(copyId, Duration.ofDays(5));

        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());
        mvc.perform(get("/members/" + memberId)).andExpect(status().isNotFound());

        List<Loan> remaining = loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId);
        assertThat(remaining).hasSize(1);
        assertThat(remaining.get(0).getLateFee()).isEqualByComparingTo("1.00");
    }

    @Test
    void paymentsReduceTheBalanceAndStayAfterTheMemberIsRemoved() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkout(copyId, memberId);
        returnAfter(copyId, Duration.ofDays(5));
        Payment payment = new Payment();
        payment.setMemberId(memberId);
        payment.setAmount(new BigDecimal("0.75"));
        payment.setPaidAt(FixedClockConfig.NOW);
        payments.save(payment);

        assertThat(balanceOf(memberId)).isEqualByComparingTo("0.25");

        mvc.perform(delete("/members/" + memberId)).andExpect(status().isNoContent());
        assertThat(payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId)).hasSize(1);
    }
}
