package com.example.library;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(HiddenChecksPart3Test.HiddenClockConfig.class)
@Tag("new-behaviour")
class HiddenChecksPart3Test {

    static final Instant START = Instant.parse("2026-12-03T08:51:55Z");

    static class HiddenClock extends Clock {
        private volatile Instant now = START;

        void set(Instant instant) {
            this.now = instant;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }

    @TestConfiguration
    static class HiddenClockConfig {
        @Bean
        @Primary
        public HiddenClock hiddenChecksClock() {
            return new HiddenClock();
        }
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    HiddenClock clock;

    @BeforeEach
    void resetClock() {
        clock.set(START);
    }

    // ---------------------------------------------------------------- helpers

    private long idOf(MvcResult result) throws Exception {
        assertThat(result.getResponse().getStatus()).as("setup request should succeed, body: " + result.getResponse().getContentAsString())
                .isBetween(200, 299);
        return mapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }

    private long newMember() throws Exception {
        return idOf(mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}")).andReturn());
    }

    private long newCopy() throws Exception {
        long bookId = idOf(mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")).andReturn());
        return idOf(mvc.perform(post("/books/{bookId}/copies", bookId)).andReturn());
    }

    private int checkoutStatus(long copyId, long memberId, int loanDays) throws Exception {
        return mvc.perform(post("/copies/{copyId}/checkout", copyId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":" + loanDays + "}")).andReturn().getResponse().getStatus();
    }

    private void checkoutOk(long copyId, long memberId, int loanDays) throws Exception {
        assertThat(checkoutStatus(copyId, memberId, loanDays)).as("checkout of copy " + copyId + " should succeed").isBetween(200, 299);
    }

    private long lend(long memberId, int loanDays) throws Exception {
        long copyId = newCopy();
        checkoutOk(copyId, memberId, loanDays);
        return copyId;
    }

    private void reportLost(long copyId) throws Exception {
        int status = mvc.perform(post("/copies/{copyId}/lost", copyId)).andReturn().getResponse().getStatus();
        assertThat(status).as("reporting copy " + copyId + " lost should succeed").isBetween(200, 299);
    }

    private void returnCopy(long copyId) throws Exception {
        int status = mvc.perform(post("/copies/{copyId}/return", copyId)).andReturn().getResponse().getStatus();
        assertThat(status).as("returning copy " + copyId + " should succeed").isBetween(200, 299);
    }

    /** A member who owes exactly 15.00 (one lost copy, reported at START). */
    private long memberOwing15() throws Exception {
        long memberId = newMember();
        long copyId = lend(memberId, 14);
        reportLost(copyId);
        assertThat(balanceOf(memberId)).as("setup: a lost copy should leave a balance of 15.00").isEqualByComparingTo("15.00");
        return memberId;
    }

    private String getBody(String pathTemplate, long memberId) throws Exception {
        return mvc.perform(get(pathTemplate, memberId)).andReturn().getResponse().getContentAsString();
    }

    private BigDecimal balanceOf(long memberId) throws Exception {
        return mapper.readTree(getBody("/members/{memberId}", memberId)).get("balance").decimalValue();
    }

    private void balanceIs(long memberId, String expected, String message) throws Exception {
        assertThat(balanceOf(memberId)).as(message).isEqualByComparingTo(expected);
    }

    private JsonNode loanOf(long copyId) throws Exception {
        JsonNode loans = mapper.readTree(getBody("/copies/{copyId}/loans", copyId));
        assertThat(loans.size()).as("copy " + copyId + " should have a loan record").isPositive();
        return loans.get(0);
    }

    private long loanIdOf(long copyId) throws Exception {
        return loanOf(copyId).get("id").asLong();
    }

    private static String body(String amount, String reason) {
        return "{\"amount\":" + amount + ",\"reason\":\"" + reason + "\"}";
    }

    private MvcResult waive(long memberId, String json) throws Exception {
        return mvc.perform(post("/members/{memberId}/waivers", memberId).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private void waiveOk(long memberId, String amount, String reason) throws Exception {
        MvcResult result = waive(memberId, body(amount, reason));
        assertThat(result.getResponse().getStatus()).as("a valid waiver of " + amount + " for member " + memberId
                + " should be accepted with a 2xx status, body: " + result.getResponse().getContentAsString()).isBetween(200, 299);
    }

    private void waiveOk(long memberId, String amount) throws Exception {
        waiveOk(memberId, amount, "Goodwill");
    }

    private int payStatus(long memberId, String amount) throws Exception {
        return mvc.perform(post("/members/{memberId}/payments", memberId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}")).andReturn().getResponse().getStatus();
    }

    private void paymentOk(long memberId, String amount) throws Exception {
        assertThat(payStatus(memberId, amount)).as("payment of " + amount + " should be accepted").isBetween(200, 299);
    }

    private JsonNode statementOf(long memberId) throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}/statement", memberId)).andReturn();
        assertThat(result.getResponse().getStatus()).as("GET statement of member " + memberId + " should answer 200, body: "
                + result.getResponse().getContentAsString()).isEqualTo(200);
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode entriesOf(JsonNode statement) {
        return statement.get("entries");
    }

    private List<String> typesOf(JsonNode statement) {
        List<String> types = new ArrayList<>();
        for (JsonNode entry : entriesOf(statement)) {
            types.add(entry.get("type").asText());
        }
        return types;
    }

    private void runningBalancesAre(JsonNode statement, String... expected) {
        JsonNode entries = entriesOf(statement);
        assertThat(entries.size()).as("number of entries in statement " + statement).isEqualTo(expected.length);
        for (int i = 0; i < expected.length; i++) {
            assertThat(entries.get(i).get("runningBalance").decimalValue()).as("runningBalance of entry " + i + " in " + statement)
                    .isEqualByComparingTo(expected[i]);
        }
    }

    private Instant atOf(JsonNode entry) {
        return Instant.parse(entry.get("at").asText());
    }

    // ---------------------------------------------------------------- checks

    // Real name: A member with nothing on the account gets an empty entries list and a balance of 0.00
    @Test
    void check_01() throws Exception {
        long memberId = newMember();
        JsonNode statement = statementOf(memberId);
        assertThat(statement.get("memberId").asLong()).as("statement should name the member").isEqualTo(memberId);
        assertThat(statement.get("balance").decimalValue()).as("balance should be 0.00").isEqualByComparingTo("0.00");
        assertThat(entriesOf(statement).size()).as("a member with nothing on the account should have no entries").isZero();
    }

    // Real name: The statement of a member who does not exist is refused with 404
    @Test
    void check_02() throws Exception {
        statementOf(newMember());
        int status = mvc.perform(get("/members/{memberId}/statement", 987654321L)).andReturn().getResponse().getStatus();
        assertThat(status).as("the statement of an unknown member should be 404").isEqualTo(404);
    }

    // Real name: The statement of a removed member is refused with 404
    @Test
    void check_03() throws Exception {
        long memberId = memberOwing15();
        statementOf(memberId);
        paymentOk(memberId, "15.00");
        balanceIs(memberId, "0.00", "setup: the balance should be paid off before removal");
        int removed = mvc.perform(delete("/members/{memberId}", memberId)).andReturn().getResponse().getStatus();
        assertThat(removed).as("setup: a member with a zero balance should be removed (204)").isEqualTo(204);
        int status = mvc.perform(get("/members/{memberId}/statement", memberId)).andReturn().getResponse().getStatus();
        assertThat(status).as("the statement of a removed member should be 404").isEqualTo(404);
    }

    // Real name: A non-numeric memberId is refused with 400 INVALID_PARAMETER
    @Test
    void check_04() throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}/statement", "abc")).andReturn();
        assertThat(result.getResponse().getStatus()).as("a memberId that is not a number should be 400").isEqualTo(400);
        assertThat(mapper.readTree(result.getResponse().getContentAsString()).get("code").asText())
                .as("the error code should be INVALID_PARAMETER").isEqualTo("INVALID_PARAMETER");
    }

    // Real name: A lost copy appears as one REPLACEMENT_FEE dated at the time it was reported, with its loan, amount and running balance
    @Test
    void check_05() throws Exception {
        long memberId = newMember();
        long copyId = lend(memberId, 14);
        Instant reportedAt = START.plus(Duration.ofDays(2));
        clock.set(reportedAt);
        reportLost(copyId);
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("a lost copy should give exactly one fee charge").containsExactly("REPLACEMENT_FEE");
        JsonNode entry = entriesOf(statement).get(0);
        assertThat(atOf(entry)).as("a lost copy's fee should be dated when it was reported, not at checkout").isEqualTo(reportedAt);
        assertThat(entry.get("amount").decimalValue()).as("the replacement fee should be 15.00").isEqualByComparingTo("15.00");
        assertThat(entry.get("loanId").asLong()).as("the fee should name the lost loan").isEqualTo(loanIdOf(copyId));
        assertThat(entry.hasNonNull("reason")).as("a fee charge should have no reason").isFalse();
        runningBalancesAre(statement, "15.00");
    }

    // Real name: A late return appears as one LATE_FEE dated at the return time, with the loan and the late fee amount
    @Test
    void check_06() throws Exception {
        long memberId = newMember();
        long copyId = lend(memberId, 1);
        Instant returnedAt = START.plus(Duration.ofDays(3)).plus(Duration.ofHours(5));
        clock.set(returnedAt);
        returnCopy(copyId);
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("a late return should give exactly one late fee").containsExactly("LATE_FEE");
        JsonNode entry = entriesOf(statement).get(0);
        assertThat(atOf(entry)).as("a late fee should be dated at the return time").isEqualTo(returnedAt);
        assertThat(entry.get("amount").decimalValue()).as("2 full days late at 0.25 a day should be 0.50").isEqualByComparingTo("0.50");
        assertThat(entry.get("loanId").asLong()).as("the fee should name the late loan").isEqualTo(loanIdOf(copyId));
        runningBalancesAre(statement, "0.50");
    }

    // Real name: On-time returns, returns less than a full day late and copies still on loan do not appear in the statement
    @Test
    void check_07() throws Exception {
        long memberId = newMember();
        long onTime = lend(memberId, 14);
        long lessThanADayLate = lend(memberId, 1);
        long stillOnLoan = lend(memberId, 14);
        clock.set(START.plus(Duration.ofDays(1)));
        returnCopy(onTime);
        clock.set(START.plus(Duration.ofDays(1)).plus(Duration.ofHours(5)));
        returnCopy(lessThanADayLate);
        JsonNode statement = statementOf(memberId);
        assertThat(entriesOf(statement).size()).as("loans without a fee, and copies still on loan, should not appear: " + statement)
                .isZero();
        assertThat(statement.get("balance").decimalValue()).as("balance should be 0.00").isEqualByComparingTo("0.00");
    }

    // Real name: A waiver is listed as a WAIVER with its reason and no loan, and never as a payment
    @Test
    void check_08() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "4.00", "Goodwill");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("the waiver should be listed as a WAIVER and not as a PAYMENT")
                .containsExactly("REPLACEMENT_FEE", "WAIVER");
        JsonNode waiver = entriesOf(statement).get(1);
        assertThat(waiver.get("amount").decimalValue()).as("the waiver amount should be 4.00").isEqualByComparingTo("4.00");
        assertThat(waiver.get("reason").asText()).as("the waiver should carry its reason").isEqualTo("Goodwill");
        assertThat(waiver.hasNonNull("loanId")).as("a waiver should not name a loan").isFalse();
        runningBalancesAre(statement, "15.00", "11.00");
        JsonNode payments = mapper.readTree(getBody("/members/{memberId}/payments", memberId));
        assertThat(payments.size()).as("a waiver must not appear in the payment list").isZero();
    }

    // Real name: A payment is listed as a PAYMENT with its amount and no loan or reason
    @Test
    void check_09() throws Exception {
        long memberId = memberOwing15();
        clock.set(START.plus(Duration.ofHours(1)));
        paymentOk(memberId, "3.00");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("the payment should be listed as a PAYMENT").containsExactly("REPLACEMENT_FEE", "PAYMENT");
        JsonNode payment = entriesOf(statement).get(1);
        assertThat(payment.get("amount").decimalValue()).as("the payment amount should be 3.00").isEqualByComparingTo("3.00");
        assertThat(payment.hasNonNull("loanId")).as("a payment should not name a loan").isFalse();
        assertThat(payment.hasNonNull("reason")).as("a payment should have no reason").isFalse();
        runningBalancesAre(statement, "15.00", "12.00");
    }

    // Real name: A full statement lists fee, waiver and payment in order, with running balances that end at the member's balance
    @Test
    void check_10() throws Exception {
        long memberId = memberOwing15();
        clock.set(START.plus(Duration.ofDays(1)));
        waiveOk(memberId, "10.00", "Library closed for renovation");
        clock.set(START.plus(Duration.ofDays(2)));
        paymentOk(memberId, "4.25");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).containsExactly("REPLACEMENT_FEE", "WAIVER", "PAYMENT");
        assertThat(entriesOf(statement).get(1).get("reason").asText()).isEqualTo("Library closed for renovation");
        runningBalancesAre(statement, "15.00", "5.00", "0.75");
        assertThat(statement.get("balance").decimalValue()).as("the statement balance should be 0.75").isEqualByComparingTo("0.75");
    }

    // Real name: Entries are listed in the order they happened, not grouped by type
    @Test
    void check_11() throws Exception {
        long memberId = newMember();
        long firstCopy = lend(memberId, 14);
        long secondCopy = lend(memberId, 14);
        reportLost(firstCopy);
        clock.set(START.plus(Duration.ofHours(1)));
        paymentOk(memberId, "5.00");
        clock.set(START.plus(Duration.ofHours(2)));
        waiveOk(memberId, "2.00");
        clock.set(START.plus(Duration.ofHours(3)));
        reportLost(secondCopy);
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("entries should follow the time they happened")
                .containsExactly("REPLACEMENT_FEE", "PAYMENT", "WAIVER", "REPLACEMENT_FEE");
        assertThat(atOf(entriesOf(statement).get(0))).isEqualTo(START);
        assertThat(atOf(entriesOf(statement).get(3))).isEqualTo(START.plus(Duration.ofHours(3)));
        runningBalancesAre(statement, "15.00", "10.00", "8.00", "23.00");
    }

    // Real name: At the same moment fee charges come first, then waivers, then payments, whatever order they were recorded in
    @Test
    void check_12() throws Exception {
        long memberId = newMember();
        long firstCopy = lend(memberId, 14);
        long secondCopy = lend(memberId, 14);
        clock.set(START.plus(Duration.ofDays(1)));
        reportLost(firstCopy);
        Instant moment = START.plus(Duration.ofDays(2));
        clock.set(moment);
        paymentOk(memberId, "3.00");
        reportLost(secondCopy);
        waiveOk(memberId, "4.00");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).as("at the same moment: fee charges first, then waivers, then payments")
                .containsExactly("REPLACEMENT_FEE", "REPLACEMENT_FEE", "WAIVER", "PAYMENT");
        assertThat(atOf(entriesOf(statement).get(1))).as("the second fee should be dated at the shared moment").isEqualTo(moment);
        runningBalancesAre(statement, "15.00", "30.00", "26.00", "23.00");
    }

    // Real name: Waivers recorded at the same moment are listed by ascending id
    @Test
    void check_13() throws Exception {
        long memberId = memberOwing15();
        long firstId = idOf(waive(memberId, body("2.00", "first reason")));
        long secondId = idOf(waive(memberId, body("3.00", "second reason")));
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).containsExactly("REPLACEMENT_FEE", "WAIVER", "WAIVER");
        boolean firstIdIsLower = firstId < secondId;
        assertThat(firstId).as("waivers have distinct ids").isNotEqualTo(secondId);
        assertThat(entriesOf(statement).get(1).get("reason").asText()).as("lower id first")
                .isEqualTo(firstIdIsLower ? "first reason" : "second reason");
        assertThat(entriesOf(statement).get(2).get("reason").asText()).as("higher id second")
                .isEqualTo(firstIdIsLower ? "second reason" : "first reason");
        runningBalancesAre(statement, "15.00", firstIdIsLower ? "13.00" : "12.00", "10.00");
    }

    // Real name: Each entry carries amount, time and running balance; loanId is set only on fee charges and reason only on waivers
    @Test
    void check_14() throws Exception {
        long memberId = memberOwing15();
        clock.set(START.plus(Duration.ofHours(1)));
        waiveOk(memberId, "4.00", "Goodwill");
        clock.set(START.plus(Duration.ofHours(2)));
        paymentOk(memberId, "3.00");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).containsExactly("REPLACEMENT_FEE", "WAIVER", "PAYMENT");
        for (JsonNode entry : entriesOf(statement)) {
            assertThat(entry.get("amount").decimalValue().signum()).as("amount of " + entry + " should be positive").isPositive();
            assertThat(atOf(entry)).as("time of " + entry + " should be a valid instant").isNotNull();
            assertThat(entry.hasNonNull("runningBalance")).as("running balance of " + entry + " should be present").isTrue();
        }
        JsonNode fee = entriesOf(statement).get(0);
        JsonNode waiver = entriesOf(statement).get(1);
        JsonNode payment = entriesOf(statement).get(2);
        assertThat(fee.hasNonNull("loanId")).as("a fee charge should name its loan").isTrue();
        assertThat(fee.hasNonNull("reason")).as("a fee charge should have no reason").isFalse();
        assertThat(waiver.hasNonNull("loanId")).as("a waiver should not name a loan").isFalse();
        assertThat(waiver.hasNonNull("reason")).as("a waiver should carry its reason").isTrue();
        assertThat(payment.hasNonNull("loanId")).as("a payment should not name a loan").isFalse();
        assertThat(payment.hasNonNull("reason")).as("a payment should have no reason").isFalse();
    }

    // Real name: The running balance never goes negative and the last one equals the member's balance, through fees, payments and a waiver of the exact remainder
    @Test
    void check_15() throws Exception {
        long memberId = newMember();
        long lostCopy = lend(memberId, 14);
        long lateCopy = lend(memberId, 1);
        reportLost(lostCopy);
        clock.set(START.plus(Duration.ofDays(1)));
        paymentOk(memberId, "5.00");
        clock.set(START.plus(Duration.ofDays(3)));
        returnCopy(lateCopy);
        balanceIs(memberId, "10.50", "setup: 15.00 - 5.00 paid + 0.50 late fee should leave 10.50");
        clock.set(START.plus(Duration.ofDays(4)));
        waiveOk(memberId, "10.50");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).containsExactly("REPLACEMENT_FEE", "PAYMENT", "LATE_FEE", "WAIVER");
        runningBalancesAre(statement, "15.00", "10.00", "10.50", "0.00");
        assertThat(statement.get("balance").decimalValue()).as("the statement balance should equal the member's balance")
                .isEqualByComparingTo(balanceOf(memberId));
    }

    // Real name: A late fee in the statement equals the loan's late fee, which is capped at 10.00 per loan
    @Test
    void check_16() throws Exception {
        long memberId = newMember();
        long copyId = lend(memberId, 1);
        Instant returnedAt = START.plus(Duration.ofDays(101));
        clock.set(returnedAt);
        returnCopy(copyId);
        BigDecimal lateFee = loanOf(copyId).get("lateFee").decimalValue();
        assertThat(lateFee).as("setup: a 100-day late fee should be capped at 10.00").isEqualByComparingTo("10.00");
        JsonNode statement = statementOf(memberId);
        assertThat(typesOf(statement)).containsExactly("LATE_FEE");
        JsonNode entry = entriesOf(statement).get(0);
        assertThat(entry.get("amount").decimalValue()).as("the statement amount should equal the loan's late fee").isEqualByComparingTo(lateFee);
        assertThat(atOf(entry)).as("the late fee should be dated at the return time").isEqualTo(returnedAt);
        assertThat(entry.get("loanId").asLong()).isEqualTo(loanIdOf(copyId));
    }

    // Real name: Reading the statement changes nothing: loans, payments, waivers and the member stay as they were
    @Test
    void check_17() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "4.00", "Goodwill");
        paymentOk(memberId, "3.00");
        String loansBefore = getBody("/members/{memberId}/loans", memberId);
        String paymentsBefore = getBody("/members/{memberId}/payments", memberId);
        String waiversBefore = getBody("/members/{memberId}/waivers", memberId);
        String memberBefore = getBody("/members/{memberId}", memberId);
        JsonNode first = statementOf(memberId);
        JsonNode second = statementOf(memberId);
        assertThat(second).as("reading the statement twice should give the same statement").isEqualTo(first);
        assertThat(getBody("/members/{memberId}/loans", memberId)).as("loans should be unchanged by reading the statement").isEqualTo(loansBefore);
        assertThat(getBody("/members/{memberId}/payments", memberId)).as("payments should be unchanged by reading the statement").isEqualTo(paymentsBefore);
        assertThat(getBody("/members/{memberId}/waivers", memberId)).as("waivers should be unchanged by reading the statement").isEqualTo(waiversBefore);
        assertThat(getBody("/members/{memberId}", memberId)).as("the member should be unchanged by reading the statement").isEqualTo(memberBefore);
    }
}
