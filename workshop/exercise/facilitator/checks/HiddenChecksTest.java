package com.example.library.integration;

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
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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
@Import(HiddenChecksTest.HiddenClockConfig.class)
@Tag("new-behaviour")
class HiddenChecksTest {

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

    private void reportLost(long copyId) throws Exception {
        int status = mvc.perform(post("/copies/{copyId}/lost", copyId)).andReturn().getResponse().getStatus();
        assertThat(status).as("reporting copy " + copyId + " lost should succeed").isBetween(200, 299);
    }

    /** A member who owes exactly 15.00 (one lost copy). */
    private long memberOwing15() throws Exception {
        long memberId = newMember();
        long copyId = newCopy();
        checkoutOk(copyId, memberId, 14);
        reportLost(copyId);
        assertThat(balanceOf(memberId)).as("setup: a lost copy should leave a balance of 15.00").isEqualByComparingTo("15.00");
        return memberId;
    }

    private JsonNode memberJson(long memberId) throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}", memberId)).andReturn();
        assertThat(result.getResponse().getStatus()).as("GET member " + memberId + " should answer 2xx, body: "
                + result.getResponse().getContentAsString()).isBetween(200, 299);
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private BigDecimal balanceOf(long memberId) throws Exception {
        return memberJson(memberId).get("balance").decimalValue();
    }

    private static String body(String amount, String reason) {
        return "{\"amount\":" + amount + ",\"reason\":\"" + reason + "\"}";
    }

    private MvcResult waive(long memberId, String json) throws Exception {
        return mvc.perform(post("/members/{memberId}/waivers", memberId).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private void waiveOk(long memberId, String amount) throws Exception {
        MvcResult result = waive(memberId, body(amount, "Goodwill"));
        assertThat(result.getResponse().getStatus()).as("a valid waiver of " + amount + " for member " + memberId
                + " should be accepted with a 2xx status, body: " + result.getResponse().getContentAsString()).isBetween(200, 299);
    }

    private void waiveRejected(long memberId, String json, String why) throws Exception {
        MvcResult result = waive(memberId, json);
        assertThat(result.getResponse().getStatus()).as("waiver " + json + " should be rejected with a 4xx status because " + why
                + ", body: " + result.getResponse().getContentAsString()).isBetween(400, 499);
    }

    private int waiveStatus(long memberId, String json) throws Exception {
        return waive(memberId, json).getResponse().getStatus();
    }

    private int payStatus(long memberId, String amount) throws Exception {
        return mvc.perform(post("/members/{memberId}/payments", memberId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}")).andReturn().getResponse().getStatus();
    }

    private void balanceIs(long memberId, String expected, String message) throws Exception {
        assertThat(balanceOf(memberId)).as(message).isEqualByComparingTo(expected);
    }

    private List<Integer> race(List<Callable<Integer>> tasks) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(tasks.size());
        CountDownLatch go = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (Callable<Integer> task : tasks) {
            futures.add(pool.submit(() -> {
                go.await();
                return task.call();
            }));
        }
        go.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get());
        }
        pool.shutdown();
        return statuses;
    }

    // ---------------------------------------------------------------- checks

    // Real name: A valid waiver is accepted and returns the created waiver with memberId, amount, reason and a waivedAt, and the member's balance drops by the amount
    @Test
    void check_01() throws Exception {
        long memberId = memberOwing15();
        MvcResult result = waive(memberId, body("2.50", "Goodwill gesture"));
        assertThat(result.getResponse().getStatus()).as("a valid waiver should be accepted with 2xx, body: "
                + result.getResponse().getContentAsString()).isBetween(200, 299);
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(json.get("id")).as("response should carry an id").isNotNull();
        assertThat(json.get("memberId").asLong()).as("response memberId should be the member").isEqualTo(memberId);
        assertThat(json.get("amount").decimalValue()).as("response amount should be the waived amount").isEqualByComparingTo("2.50");
        assertThat(json.get("reason").asText()).as("response reason should be the given reason").contains("Goodwill gesture");
        assertThat(json.get("waivedAt")).as("response should carry waivedAt").isNotNull();
        balanceIs(memberId, "12.50", "balance should drop from 15.00 to 12.50 after waiving 2.50");
    }

    // Real name: The waiver is stamped with the time it was recorded, taken from the application clock
    @Test
    void check_02() throws Exception {
        long memberId = memberOwing15();
        Instant later = START.plus(Duration.ofHours(3)).plusSeconds(7);
        clock.set(later);
        MvcResult result = waive(memberId, body("1.00", "Clock check"));
        assertThat(result.getResponse().getStatus()).as("waiver should be accepted").isBetween(200, 299);
        JsonNode json = mapper.readTree(result.getResponse().getContentAsString());
        assertThat(Instant.parse(json.get("waivedAt").asText())).as("waivedAt should be the clock time when the waiver was recorded")
                .isEqualTo(later);
    }

    // Real name: A waiver lowers the balance shown on the member, in the member list and in the member summary, and leaves other members alone
    @Test
    void check_03() throws Exception {
        long memberId = memberOwing15();
        long other = memberOwing15();
        waiveOk(memberId, "4.00");
        balanceIs(memberId, "11.00", "GET /members/{id} balance should be 11.00 after waiving 4.00 of 15.00");
        balanceIs(other, "15.00", "another member's balance should not change");

        JsonNode list = mapper.readTree(mvc.perform(get("/members")).andReturn().getResponse().getContentAsString());
        BigDecimal listed = null;
        for (JsonNode m : list) {
            if (m.get("id").asLong() == memberId) {
                listed = m.get("balance").decimalValue();
            }
        }
        assertThat(listed).as("member should appear in GET /members").isNotNull();
        assertThat(listed).as("GET /members balance should be 11.00 after the waiver").isEqualByComparingTo("11.00");

        MvcResult summary = mvc.perform(get("/members/{memberId}/summary", memberId)).andReturn();
        assertThat(summary.getResponse().getStatus()).as("summary should answer 2xx").isBetween(200, 299);
        assertThat(mapper.readTree(summary.getResponse().getContentAsString()).get("balance").decimalValue())
                .as("summary balance should be 11.00 after the waiver").isEqualByComparingTo("11.00");
    }

    // Real name: A waiver is never listed or counted as a payment, so the payment list only shows real payments and balance equals fees minus payments minus waivers
    @Test
    void check_04() throws Exception {
        long onlyWaiver = memberOwing15();
        waiveOk(onlyWaiver, "6.00");
        JsonNode none = mapper.readTree(mvc.perform(get("/members/{memberId}/payments", onlyWaiver)).andReturn().getResponse()
                .getContentAsString());
        assertThat(none.size()).as("a waiver must not show up in the payment list").isZero();

        long mixed = memberOwing15();
        assertThat(payStatus(mixed, "3.00")).as("payment of 3.00 should be accepted").isBetween(200, 299);
        waiveOk(mixed, "4.00");
        JsonNode payments = mapper.readTree(mvc.perform(get("/members/{memberId}/payments", mixed)).andReturn().getResponse()
                .getContentAsString());
        assertThat(payments.size()).as("only the one real payment should be listed, not the waiver").isEqualTo(1);
        assertThat(payments.get(0).get("amount").decimalValue()).as("the listed payment keeps its amount").isEqualByComparingTo("3.00");
        balanceIs(mixed, "8.00", "balance should be 15.00 - 3.00 paid - 4.00 waived");
    }

    // Real name: A waiver of exactly the whole balance is accepted and brings the balance to zero, after which no further waiver is possible
    @Test
    void check_05() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "15.00");
        balanceIs(memberId, "0.00", "balance should be 0.00 after waiving everything");
        waiveRejected(memberId, body("0.01", "Too much"), "the member no longer owes anything");
        balanceIs(memberId, "0.00", "balance should still be 0.00 after the refused waiver");
    }

    // Real name: A waiver larger than the current balance is refused and changes nothing, while the exact remaining balance is still accepted
    @Test
    void check_06() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "5.00");
        waiveRejected(memberId, body("10.01", "Too much"), "it is larger than the remaining balance of 10.00");
        balanceIs(memberId, "10.00", "balance should still be 10.00 after the refused waiver");
        waiveOk(memberId, "10.00");
        balanceIs(memberId, "0.00", "balance should be 0.00 after waiving the exact remainder");
    }

    // Real name: A member who has no balance cannot receive a waiver
    @Test
    void check_07() throws Exception {
        long withFee = memberOwing15();
        waiveOk(withFee, "1.00");
        long clean = newMember();
        waiveRejected(clean, body("1.00", "Nothing owed"), "the member has no balance");
        balanceIs(clean, "0.00", "a member without fees should keep a balance of 0.00");
    }

    // Real name: A waiver for a member that does not exist is refused with 404 like every other unknown member
    @Test
    void check_08() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        MvcResult result = waive(987654321L, body("1.00", "Nobody"));
        assertThat(result.getResponse().getStatus()).as("a waiver for an unknown member should be 404 (README: unknown members give 404)")
                .isEqualTo(404);
    }

    // Real name: Zero and negative waiver amounts are refused and change nothing
    @Test
    void check_09() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        for (String amount : new String[] { "0", "0.00", "-1", "-0.01" }) {
            waiveRejected(memberId, body(amount, "Bad amount"), "the amount " + amount + " is not greater than zero");
        }
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A waiver without an amount is refused and changes nothing
    @Test
    void check_10() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        waiveRejected(memberId, "{\"reason\":\"No amount\"}", "the amount is missing");
        waiveRejected(memberId, "{\"amount\":null,\"reason\":\"No amount\"}", "the amount is null");
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A waiver amount with more than two decimal places is refused and changes nothing
    @Test
    void check_11() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        for (String amount : new String[] { "0.001", "1.005", "2.999", "3.141" }) {
            waiveRejected(memberId, body(amount, "Too precise"), "the amount " + amount + " has more than two decimals");
        }
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A waiver without a reason, or with a null reason, is refused and changes nothing
    @Test
    void check_12() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        waiveRejected(memberId, "{\"amount\":1.00}", "the reason is missing");
        waiveRejected(memberId, "{\"amount\":1.00,\"reason\":null}", "the reason is null");
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A blank or whitespace-only reason is refused and changes nothing
    @Test
    void check_13() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        waiveRejected(memberId, body("1.00", ""), "the reason is empty");
        waiveRejected(memberId, body("1.00", "   "), "the reason is only spaces");
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A reason longer than 200 characters after trimming is refused, even when it is padded with spaces
    @Test
    void check_14() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        waiveRejected(memberId, body("1.00", "x".repeat(201)), "the reason has 201 characters");
        waiveRejected(memberId, body("1.00", "  " + "x".repeat(201) + "  "), "the trimmed reason has 201 characters");
        balanceIs(memberId, "14.00", "only the first valid waiver of 1.00 should have counted");
    }

    // Real name: A reason of exactly 200 characters is accepted
    @Test
    void check_15() throws Exception {
        long memberId = memberOwing15();
        MvcResult result = waive(memberId, body("1.00", "x".repeat(200)));
        assertThat(result.getResponse().getStatus()).as("a reason of exactly 200 characters should be accepted, body: "
                + result.getResponse().getContentAsString()).isBetween(200, 299);
        balanceIs(memberId, "14.00", "balance should drop by the accepted waiver");
    }

    // Real name: Leading and trailing spaces do not count towards the 200 character limit of the reason
    @Test
    void check_16() throws Exception {
        long memberId = memberOwing15();
        MvcResult result = waive(memberId, body("1.00", "     " + "x".repeat(200) + "     "));
        assertThat(result.getResponse().getStatus()).as("a 200 character reason padded with spaces should be accepted because spaces are"
                + " removed before counting, body: " + result.getResponse().getContentAsString()).isBetween(200, 299);
        balanceIs(memberId, "14.00", "balance should drop by the accepted waiver");
    }

    // Real name: A waiver that takes the balance below the fee limit lets the member check out again at once
    @Test
    void check_17() throws Exception {
        long memberId = memberOwing15();
        long copyId = newCopy();
        assertThat(checkoutStatus(copyId, memberId, 14)).as("with a balance of 15.00 checkout should be refused (fee limit 5.00)")
                .isBetween(400, 499);
        waiveOk(memberId, "10.01");
        balanceIs(memberId, "4.99", "balance should be 4.99");
        assertThat(checkoutStatus(copyId, memberId, 14)).as("with a balance of 4.99 after a waiver checkout should work straight away")
                .isBetween(200, 299);
    }

    // Real name: The member's blocked flag follows the waiver: exactly 5.00 stays blocked, 4.99 is not blocked
    @Test
    void check_18() throws Exception {
        long memberId = memberOwing15();
        assertThat(memberJson(memberId).get("blocked").asBoolean()).as("a balance of 15.00 should be blocked").isTrue();
        waiveOk(memberId, "10.00");
        assertThat(memberJson(memberId).get("blocked").asBoolean()).as("a balance of exactly 5.00 is still at the fee limit, so blocked")
                .isTrue();
        long copyId = newCopy();
        assertThat(checkoutStatus(copyId, memberId, 14)).as("checkout at a balance of exactly 5.00 should still be refused")
                .isBetween(400, 499);
        waiveOk(memberId, "0.01");
        assertThat(memberJson(memberId).get("blocked").asBoolean()).as("a balance of 4.99 should no longer be blocked").isFalse();
    }

    // Real name: After a waiver a payment cannot exceed the remaining balance, but the exact remainder can be paid
    @Test
    void check_19() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "10.00");
        assertThat(payStatus(memberId, "5.01")).as("paying 5.01 when only 5.00 is left after a waiver should be refused with 4xx")
                .isBetween(400, 499);
        balanceIs(memberId, "5.00", "balance should be unchanged by the refused payment");
        assertThat(payStatus(memberId, "5.00")).as("paying the exact remainder should work").isBetween(200, 299);
        balanceIs(memberId, "0.00", "balance should be zero");
    }

    // Real name: After a payment a waiver cannot exceed the remaining balance, but the exact remainder can be waived
    @Test
    void check_20() throws Exception {
        long memberId = memberOwing15();
        assertThat(payStatus(memberId, "10.00")).as("payment of 10.00 should work").isBetween(200, 299);
        waiveRejected(memberId, body("5.01", "Too much"), "only 5.00 is left after the payment");
        balanceIs(memberId, "5.00", "balance should be unchanged by the refused waiver");
        waiveOk(memberId, "5.00");
        balanceIs(memberId, "0.00", "balance should be zero");
    }

    // Real name: Several waivers one after another together can never exceed what the member owes
    @Test
    void check_21() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "4.00");
        waiveOk(memberId, "4.00");
        balanceIs(memberId, "7.00", "two waivers of 4.00 should leave 7.00");
        waiveRejected(memberId, body("7.01", "Too much"), "only 7.00 is left after the earlier waivers");
        balanceIs(memberId, "7.00", "balance should be unchanged by the refused waiver");
        waiveOk(memberId, "7.00");
        balanceIs(memberId, "0.00", "balance should be zero");
    }

    // Real name: Waivers recorded at the same moment cannot together exceed the balance
    @Test
    void check_22() throws Exception {
        long memberId = memberOwing15();
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            tasks.add(() -> waiveStatus(memberId, body("10.00", "Race")));
        }
        List<Integer> statuses = race(tasks);
        long accepted = statuses.stream().filter(s -> s >= 200 && s < 300).count();
        assertThat(accepted).as("of four simultaneous waivers of 10.00 against a balance of 15.00 exactly one can succeed, statuses: "
                + statuses).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s >= 400 && s < 500).count()).as("the others should be refused with 4xx, statuses: "
                + statuses).isEqualTo(3);
        balanceIs(memberId, "5.00", "balance should be 15.00 - 10.00 and never negative");
    }

    // Real name: A waiver and payments recorded at the same moment cannot together exceed the balance
    @Test
    void check_23() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "1.00");
        List<Callable<Integer>> tasks = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            tasks.add(() -> waiveStatus(memberId, body("10.00", "Race")));
            tasks.add(() -> payStatus(memberId, "10.00"));
        }
        List<Integer> statuses = race(tasks);
        long accepted = statuses.stream().filter(s -> s >= 200 && s < 300).count();
        assertThat(accepted).as("of six simultaneous waivers/payments of 10.00 against a balance of 14.00 exactly one can succeed, statuses: "
                + statuses).isEqualTo(1);
        assertThat(statuses.stream().filter(s -> s >= 400 && s < 500).count()).as("the others should be refused with 4xx, statuses: "
                + statuses).isEqualTo(5);
        balanceIs(memberId, "4.00", "balance should be 14.00 - 10.00 and never negative");
    }

    // Real name: A member who received a waiver can still be removed, and a waiver for the removed member is refused as unknown
    @Tag("superseded-by-part2")
    @Test
    void check_24() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "3.00");
        int removed = mvc.perform(delete("/members/{memberId}", memberId)).andReturn().getResponse().getStatus();
        assertThat(removed).as("a member with a waiver should be removable (204)").isEqualTo(204);
        int gone = mvc.perform(get("/members/{memberId}", memberId)).andReturn().getResponse().getStatus();
        assertThat(gone).as("the removed member should be gone (404)").isEqualTo(404);
        assertThat(waive(memberId, body("1.00", "After removal")).getResponse().getStatus())
                .as("a waiver for a removed member should be 404").isEqualTo(404);
    }

    // Real name: Fees that arrive after a waiver (late return, lost copy) are added on top of the lowered balance and are not swallowed
    @Test
    void check_25() throws Exception {
        long memberId = newMember();
        long lateCopy = newCopy();
        long lostCopy = newCopy();
        checkoutOk(lateCopy, memberId, 1);
        checkoutOk(lostCopy, memberId, 28);
        reportLost(lostCopy);
        balanceIs(memberId, "15.00", "lost copy should cost 15.00");
        waiveOk(memberId, "15.00");
        balanceIs(memberId, "0.00", "balance should be zero after waiving everything");

        clock.set(START.plus(Duration.ofDays(5)));
        int returned = mvc.perform(post("/copies/{copyId}/return", lateCopy)).andReturn().getResponse().getStatus();
        assertThat(returned).as("returning a late copy after a waiver should still work").isBetween(200, 299);
        balanceIs(memberId, "1.00", "late fee of 4 full days at 0.25 should be the whole balance after the waiver");

        waiveOk(memberId, "1.00");
        long another = newCopy();
        checkoutOk(another, memberId, 14);
        reportLost(another);
        balanceIs(memberId, "15.00", "a second lost copy after a full waiver should add 15.00");
    }
}
