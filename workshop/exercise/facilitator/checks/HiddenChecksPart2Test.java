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
@Import(HiddenChecksPart2Test.HiddenClockConfig.class)
class HiddenChecksPart2Test {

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
        public HiddenClock hiddenChecksPart2Clock() {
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

    private long newBook() throws Exception {
        return idOf(mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")).andReturn());
    }

    private long newCopyOf(long bookId) throws Exception {
        return idOf(mvc.perform(post("/books/{bookId}/copies", bookId)).andReturn());
    }

    private long newCopy() throws Exception {
        return newCopyOf(newBook());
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

    private int reserveStatus(long bookId, long memberId) throws Exception {
        return mvc.perform(post("/books/{bookId}/reservations", bookId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andReturn().getResponse().getStatus();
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

    private MvcResult memberResponse(long memberId) throws Exception {
        return mvc.perform(get("/members/{memberId}", memberId)).andReturn();
    }

    private JsonNode memberJson(long memberId) throws Exception {
        MvcResult result = memberResponse(memberId);
        assertThat(result.getResponse().getStatus()).as("GET member " + memberId + " should answer 2xx, body: "
                + result.getResponse().getContentAsString()).isBetween(200, 299);
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private BigDecimal balanceOf(long memberId) throws Exception {
        return memberJson(memberId).get("balance").decimalValue();
    }

    private void balanceIs(long memberId, String expected, String message) throws Exception {
        assertThat(balanceOf(memberId)).as(message).isEqualByComparingTo(expected);
    }

    private static String body(String amount, String reason) {
        return "{\"amount\":" + amount + ",\"reason\":\"" + reason + "\"}";
    }

    private MvcResult waive(long memberId, String json) throws Exception {
        return mvc.perform(post("/members/{memberId}/waivers", memberId).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn();
    }

    private int waiveStatus(long memberId, String json) throws Exception {
        return waive(memberId, json).getResponse().getStatus();
    }

    private void waiveOk(long memberId, String amount) throws Exception {
        MvcResult result = waive(memberId, body(amount, "Goodwill"));
        assertThat(result.getResponse().getStatus()).as("a valid waiver of " + amount + " for member " + memberId
                + " should be accepted with a 2xx status, body: " + result.getResponse().getContentAsString()).isBetween(200, 299);
    }

    private int payStatus(long memberId, String amount) throws Exception {
        return mvc.perform(post("/members/{memberId}/payments", memberId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}")).andReturn().getResponse().getStatus();
    }

    private JsonNode waiversOf(long memberId) throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}/waivers", memberId)).andReturn();
        assertThat(result.getResponse().getStatus()).as("GET waivers of member " + memberId + " should answer 200, body: "
                + result.getResponse().getContentAsString()).isEqualTo(200);
        return mapper.readTree(result.getResponse().getContentAsString());
    }

    private static List<BigDecimal> amountsOf(JsonNode waivers) {
        List<BigDecimal> amounts = new ArrayList<>();
        for (JsonNode waiver : waivers) {
            amounts.add(waiver.get("amount").decimalValue().stripTrailingZeros());
        }
        return amounts;
    }

    private MvcResult deleteMember(long memberId) throws Exception {
        return mvc.perform(delete("/members/{memberId}", memberId)).andReturn();
    }

    private int deleteStatus(long memberId) throws Exception {
        return deleteMember(memberId).getResponse().getStatus();
    }

    private void removeOk(long memberId) throws Exception {
        MvcResult result = deleteMember(memberId);
        assertThat(result.getResponse().getStatus()).as("member " + memberId + " owing nothing should be removed with 204, body: "
                + result.getResponse().getContentAsString()).isEqualTo(204);
    }

    private JsonNode assertErrorCode(MvcResult result, int status, String code, String why) throws Exception {
        String content = result.getResponse().getContentAsString();
        assertThat(result.getResponse().getStatus()).as(why + ", body: " + content).isEqualTo(status);
        JsonNode error = mapper.readTree(content);
        assertThat(error.get("code").asText()).as(why + ", body: " + content).isEqualTo(code);
        return error;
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

    private int memberStatus(long memberId) throws Exception {
        return memberResponse(memberId).getResponse().getStatus();
    }

    private void assertRemovalSettled(long memberId, int removal, List<Integer> statuses) throws Exception {
        assertThat(removal).as("removal should be 204 or 409, statuses: " + statuses).isIn(204, 409);
        if (removal == 204) {
            assertThat(memberStatus(memberId)).as("a removed member should be gone (404)").isEqualTo(404);
        } else {
            balanceIs(memberId, "0.00", "a refused removal means the balance was cleared, so it must be 0.00 once both requests are done");
        }
    }

    // ---------------------------------------------------------------- checks

    // Real name: GET /members/{memberId}/waivers lists each waiver with id, memberId, amount, reason and waivedAt
    @Test
    @Tag("new-behaviour")
    void check_01() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "2.50");
        JsonNode waivers = waiversOf(memberId);
        assertThat(waivers.size()).as("the member should have one waiver listed").isEqualTo(1);
        JsonNode first = waivers.get(0);
        assertThat(first.get("id")).as("each waiver should carry an id").isNotNull();
        assertThat(first.get("memberId").asLong()).as("memberId should be the member").isEqualTo(memberId);
        assertThat(first.get("amount").decimalValue()).as("amount should be the waived amount").isEqualByComparingTo("2.50");
        assertThat(first.get("reason").asText()).as("reason should be the given reason").isEqualTo("Goodwill");
        assertThat(first.get("waivedAt")).as("each waiver should carry waivedAt").isNotNull();
    }

    // Real name: A member with no waivers gets an empty list, and a payment is never listed as a waiver
    @Test
    @Tag("new-behaviour")
    void check_02() throws Exception {
        long memberId = memberOwing15();
        JsonNode none = waiversOf(memberId);
        assertThat(none.isArray()).as("the list should be a JSON array").isTrue();
        assertThat(none.size()).as("a member with no waivers should get an empty list").isZero();

        assertThat(payStatus(memberId, "3.00")).as("payment of 3.00 should be accepted").isBetween(200, 299);
        assertThat(waiversOf(memberId).size()).as("a payment must not show up in the waiver list").isZero();

        assertThat(waiversOf(newMember()).size()).as("a member without fees should get an empty list").isZero();
    }

    // Real name: Waivers are listed newest first by waivedAt, then by descending id
    @Test
    @Tag("new-behaviour")
    void check_03() throws Exception {
        long memberId = memberOwing15();
        clock.set(START.plus(Duration.ofHours(2)));
        long firstId = idOf(waive(memberId, body("1.00", "Goodwill")));
        clock.set(START.plus(Duration.ofHours(1)));
        long olderId = idOf(waive(memberId, body("2.00", "Goodwill")));
        clock.set(START.plus(Duration.ofHours(2)));
        long secondId = idOf(waive(memberId, body("3.00", "Goodwill")));
        JsonNode waivers = waiversOf(memberId);
        assertThat(List.of(firstId, olderId, secondId)).as("created waiver ids").doesNotHaveDuplicates();
        assertThat(waivers.size()).isEqualTo(3);
        assertThat(waivers.get(0).get("id").asLong()).as("highest id at the newest time").isEqualTo(Math.max(firstId, secondId));
        assertThat(waivers.get(1).get("id").asLong()).as("lowest id at the newest time").isEqualTo(Math.min(firstId, secondId));
        assertThat(waivers.get(2).get("id").asLong()).as("older time comes last").isEqualTo(olderId);
    }

    // Real name: A member's waiver list shows only that member's own waivers
    @Test
    @Tag("new-behaviour")
    void check_04() throws Exception {
        long first = memberOwing15();
        long second = memberOwing15();
        waiveOk(first, "1.00");
        waiveOk(second, "2.00");
        waiveOk(second, "3.00");
        JsonNode firstWaivers = waiversOf(first);
        assertThat(amountsOf(firstWaivers)).as("the first member should only list their own waiver").containsExactly(new BigDecimal("1"));
        assertThat(firstWaivers.get(0).get("memberId").asLong()).as("the listed waiver should belong to the first member").isEqualTo(first);
        assertThat(amountsOf(waiversOf(second))).as("the second member should only list their two waivers")
                .containsExactlyInAnyOrder(new BigDecimal("2"), new BigDecimal("3"));
    }

    // Real name: A waiver list request with a memberId that is not a number is refused with 400 INVALID_PARAMETER
    @Test
    @Tag("new-behaviour")
    void check_05() throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}/waivers", "abc")).andReturn();
        JsonNode error = assertErrorCode(result, 400, "INVALID_PARAMETER", "a non-numeric memberId should be refused");
        assertThat(error.get("field").asText()).as("field should name the path parameter").isEqualTo("memberId");
    }

    // Real name: A waiver list for a member that does not exist is refused with 404
    @Test
    @Tag("new-behaviour")
    void check_06() throws Exception {
        MvcResult result = mvc.perform(get("/members/{memberId}/waivers", 987654321L)).andReturn();
        assertThat(result.getResponse().getStatus()).as("the waiver list of an unknown member should be 404").isEqualTo(404);
    }

    // Real name: A member who still owes money cannot be removed, and the refusal names MEMBER_HAS_BALANCE on memberId
    @Test
    @Tag("new-behaviour")
    void check_07() throws Exception {
        long memberId = memberOwing15();
        JsonNode error = assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_BALANCE",
                "a member owing 15.00 should not be removable");
        assertThat(error.get("field").asText()).as("field should be memberId").isEqualTo("memberId");
        assertThat(memberStatus(memberId)).as("the refused member should still exist").isEqualTo(200);
        balanceIs(memberId, "15.00", "the refused removal should leave the balance at 15.00");
    }

    // Real name: A refused removal changes nothing: the balance, payments, waivers and loans stay as they were
    @Test
    @Tag("new-behaviour")
    void check_08() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "4.00");
        assertThat(payStatus(memberId, "3.00")).as("payment of 3.00 should be accepted").isBetween(200, 299);
        balanceIs(memberId, "8.00", "setup: balance should be 15.00 - 4.00 waived - 3.00 paid");

        assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_BALANCE", "a member owing 8.00 should not be removable");

        balanceIs(memberId, "8.00", "the balance should be unchanged by the refused removal");
        JsonNode payments = mapper.readTree(mvc.perform(get("/members/{memberId}/payments", memberId)).andReturn()
                .getResponse().getContentAsString());
        assertThat(payments.size()).as("the payment should still be listed").isEqualTo(1);
        assertThat(waiversOf(memberId).size()).as("the waiver should still be listed").isEqualTo(1);
        JsonNode loans = mapper.readTree(mvc.perform(get("/members/{memberId}/loans", memberId)).andReturn()
                .getResponse().getContentAsString());
        assertThat(loans.size()).as("the loan record should still be listed").isEqualTo(1);
    }

    // Real name: A refused removal keeps the member's reservations in place
    @Test
    @Tag("new-behaviour")
    void check_09() throws Exception {
        long bookId = newBook();
        long copyId = newCopyOf(bookId);
        checkoutOk(copyId, newMember(), 14);
        long memberId = memberOwing15();
        assertThat(reserveStatus(bookId, memberId)).as("reserving a checked-out book should be accepted").isBetween(200, 299);

        assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_BALANCE", "a member owing 15.00 should not be removable");

        MvcResult reservation = mvc.perform(get("/books/{bookId}/reservations/{memberId}", bookId, memberId)).andReturn();
        assertThat(reservation.getResponse().getStatus()).as("the reservation should still exist after the refused removal").isEqualTo(200);
        assertThat(mapper.readTree(reservation.getResponse().getContentAsString()).get("position").asInt())
                .as("the reservation should keep its place in the queue").isEqualTo(1);
    }

    // Real name: A member with checked-out copies is refused for those copies first, even when the member also owes money
    @Test
    @Tag("regression")
    void check_10() throws Exception {
        long memberId = newMember();
        long onLoan = newCopy();
        long lost = newCopy();
        checkoutOk(onLoan, memberId, 14);
        checkoutOk(lost, memberId, 14);
        reportLost(lost);
        balanceIs(memberId, "15.00", "setup: the lost copy should leave a balance of 15.00");

        assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_CHECKED_OUT_COPIES",
                "a member with a copy still on loan should be refused for that copy first");
        balanceIs(memberId, "15.00", "the refused removal should leave the balance unchanged");
    }

    // Real name: A member with checked-out copies is refused for those copies even when the balance is zero
    @Test
    @Tag("regression")
    void check_11() throws Exception {
        long memberId = newMember();
        checkoutOk(newCopy(), memberId, 14);
        assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_CHECKED_OUT_COPIES",
                "a member with a copy on loan should be refused whatever the balance");
    }

    // Real name: A member who never had fees, payments or waivers can be removed, and is gone afterwards
    @Test
    @Tag("regression")
    void check_12() throws Exception {
        long memberId = newMember();
        removeOk(memberId);
        assertThat(memberStatus(memberId)).as("the removed member should be gone (404)").isEqualTo(404);
    }

    // Real name: A member whose balance is brought to 0.00 by a payment can be removed straight away
    @Test
    @Tag("regression")
    void check_13() throws Exception {
        long memberId = memberOwing15();
        assertThat(payStatus(memberId, "15.00")).as("payment of the full 15.00 should be accepted").isBetween(200, 299);
        balanceIs(memberId, "0.00", "setup: the balance should be 0.00 after paying it off");
        removeOk(memberId);
        assertThat(memberStatus(memberId)).as("the removed member should be gone (404)").isEqualTo(404);
    }

    // Real name: A member whose balance is brought to 0.00 by a waiver can be removed, and their waiver list is then 404
    @Test
    @Tag("new-behaviour")
    void check_14() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "15.00");
        balanceIs(memberId, "0.00", "setup: the balance should be 0.00 after waiving everything");
        removeOk(memberId);
        assertThat(memberStatus(memberId)).as("the removed member should be gone (404)").isEqualTo(404);
        assertThat(mvc.perform(get("/members/{memberId}/waivers", memberId)).andReturn().getResponse().getStatus())
                .as("the waiver list of a removed member should be 404").isEqualTo(404);
    }

    // Real name: A balance of 0.01 is still owed, so the member cannot be removed until it is waived to 0.00
    @Test
    @Tag("new-behaviour")
    void check_15() throws Exception {
        long memberId = memberOwing15();
        waiveOk(memberId, "14.99");
        balanceIs(memberId, "0.01", "setup: the balance should be 0.01");
        assertErrorCode(deleteMember(memberId), 409, "MEMBER_HAS_BALANCE", "a balance of 0.01 is still above 0.00");
        waiveOk(memberId, "0.01");
        removeOk(memberId);
    }

    // Real name: A removal and a waiver for the same member at the same time end the same as one after the other, in either order
    @Test
    @Tag("new-behaviour")
    void check_16() throws Exception {
        long memberId = memberOwing15();
        List<Callable<Integer>> tasks = new ArrayList<>();
        tasks.add(() -> deleteStatus(memberId));
        tasks.add(() -> waiveStatus(memberId, body("15.00", "Race")));
        List<Integer> statuses = race(tasks);
        assertThat(statuses.get(1)).as("waiving the whole balance should always be accepted, statuses: " + statuses)
                .isBetween(200, 299);
        assertRemovalSettled(memberId, statuses.get(0), statuses);
    }

    // Real name: A removal and a payment for the same member at the same time end the same as one after the other, in either order
    @Test
    @Tag("new-behaviour")
    void check_17() throws Exception {
        long memberId = memberOwing15();
        List<Callable<Integer>> tasks = new ArrayList<>();
        tasks.add(() -> deleteStatus(memberId));
        tasks.add(() -> payStatus(memberId, "15.00"));
        List<Integer> statuses = race(tasks);
        assertThat(statuses.get(1)).as("paying the whole balance should always be accepted, statuses: " + statuses)
                .isBetween(200, 299);
        assertRemovalSettled(memberId, statuses.get(0), statuses);
    }
}
