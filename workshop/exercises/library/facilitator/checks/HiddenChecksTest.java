package com.example.library;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeEach;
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
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class HiddenChecksTest {

    static final Instant START = Instant.parse("2030-01-01T00:00:00Z");

    @TestConfiguration
    static class Config {
        @Bean
        @Primary
        Clock hiddenTestClock() {
            return new Clock() {
                public java.time.ZoneId getZone() {
                    return ZoneOffset.UTC;
                }

                public Clock withZone(java.time.ZoneId zone) {
                    return this;
                }

                public Instant instant() {
                    return now;
                }
            };
        }
    }

    static volatile Instant now = START;
    static final AtomicInteger counter = new AtomicInteger();

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void resetClock() {
        now = START;
    }

    // ---------- helpers (every route is a literal) ----------

    private static long idOf(String body) {
        Matcher m = Pattern.compile("\"id\":(\\d+)").matcher(body);
        assertTrue(m.find(), "response should contain an id: " + body);
        return Long.parseLong(m.group(1));
    }

    private long createMember() throws Exception {
        String body = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Pat\",\"email\":\"hc" + counter.incrementAndGet() + "@example.com\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return idOf(body);
    }

    private long createCopy() throws Exception {
        String book = mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"T" + counter.incrementAndGet() + "\",\"author\":\"A\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String copy = mvc.perform(post("/books/{bookId}/copies", idOf(book))).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return idOf(copy);
    }

    private ResultActions checkoutRaw(long copy, long member, int days) throws Exception {
        return mvc.perform(post("/copies/{copyId}/checkout", copy).contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}"));
    }

    private void checkout(long copy, long member, int days) throws Exception {
        checkoutRaw(copy, member, days).andExpect(status().isOk());
    }

    private void lose(long copy) throws Exception {
        mvc.perform(post("/copies/{copyId}/lost", copy)).andExpect(status().isOk());
    }

    // Member whose balance is 15.00 (one lost-copy replacement fee), no open loans.
    private long memberOwing15() throws Exception {
        long member = createMember();
        long copy = createCopy();
        checkout(copy, member, 1);
        lose(copy);
        assertBalance(member, 15.0);
        return member;
    }

    private ResultActions waiveRaw(long member, String json) throws Exception {
        return mvc.perform(post("/members/{memberId}/waivers", member).contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions waiveTry(long member, String amount, String reason) throws Exception {
        return waiveRaw(member, "{\"amount\":" + amount + ",\"reason\":\"" + reason + "\"}");
    }

    private void waive(long member, String amount, String reason) throws Exception {
        waiveTry(member, amount, reason).andExpect(status().isCreated());
    }

    private void pay(long member, String amount) throws Exception {
        mvc.perform(post("/members/{memberId}/payments", member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}")).andExpect(status().isCreated());
    }

    private ResultActions payTry(long member, String amount) throws Exception {
        return mvc.perform(post("/members/{memberId}/payments", member).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}"));
    }

    private void assertBalance(long member, double expected) throws Exception {
        mvc.perform(get("/members/{memberId}", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(expected));
    }

    private void assertWaiverCount(long member, int count) throws Exception {
        mvc.perform(get("/members/{memberId}/waivers", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(count));
    }

    private void assertNothingChanged(long member, double balance) throws Exception {
        assertBalance(member, balance);
        assertWaiverCount(member, 0);
    }

    // ---------- checks ----------

    // Real name: Recording a valid waiver returns 201 with the member id, the amount and the reason, plus an id and a waivedAt
    @Test
    void check_01() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "4.00", "Library was closed")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.memberId").value(member))
                .andExpect(jsonPath("$.amount").value(4.0))
                .andExpect(jsonPath("$.reason").value("Library was closed"))
                .andExpect(jsonPath("$.waivedAt").exists());
    }

    // Real name: A waiver lowers the balance shown in the member details by exactly the waived amount
    @Test
    void check_02() throws Exception {
        long member = memberOwing15();
        waive(member, "4.00", "closed");
        assertBalance(member, 11.0);
        waive(member, "0.01", "rounding");
        assertBalance(member, 10.99);
    }

    // Real name: A waiver lowers the balance of that member in the member list as well
    @Test
    void check_03() throws Exception {
        long member = memberOwing15();
        waive(member, "6.50", "closed");
        mvc.perform(get("/members")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==%d)].balance", member).value(
                        org.hamcrest.Matchers.contains(8.5)));
    }

    // Real name: A waiver lowers the balance reported in the member summary
    @Test
    void check_04() throws Exception {
        long member = memberOwing15();
        waive(member, "5.25", "closed");
        mvc.perform(get("/members/{memberId}/summary", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(9.75));
    }

    // Real name: A waiver that brings the balance below 5.00 unblocks the member at once and checkout works again
    @Test
    void check_05() throws Exception {
        long member = memberOwing15();
        long copy = createCopy();
        checkoutRaw(copy, member, 14).andExpect(status().isConflict());
        mvc.perform(get("/members/{memberId}", member)).andExpect(jsonPath("$.blocked").value(true));

        waive(member, "10.01", "closed");

        assertBalance(member, 4.99);
        mvc.perform(get("/members/{memberId}", member)).andExpect(jsonPath("$.blocked").value(false));
        checkoutRaw(copy, member, 14).andExpect(status().isOk());
    }

    // Real name: A waiver that leaves the balance at exactly 5.00 keeps the member blocked from checkouts
    @Test
    void check_06() throws Exception {
        long member = memberOwing15();
        long copy = createCopy();
        waive(member, "10.00", "closed");
        assertBalance(member, 5.0);
        mvc.perform(get("/members/{memberId}", member)).andExpect(jsonPath("$.blocked").value(true));
        checkoutRaw(copy, member, 14).andExpect(status().isConflict());
    }

    // Real name: Waiving the whole balance is allowed and leaves a balance of zero
    @Test
    void check_07() throws Exception {
        long member = memberOwing15();
        waive(member, "15.00", "all forgiven");
        assertBalance(member, 0.0);
        waiveTry(member, "0.01", "too much").andExpect(status().is4xxClientError());
        assertWaiverCount(member, 1);
    }

    // Real name: A waiver larger than the current balance is rejected and nothing changes
    @Test
    void check_08() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "15.01", "too much").andExpect(status().is4xxClientError());
        assertNothingChanged(member, 15.0);
        long clean = createMember();
        waiveTry(clean, "0.01", "no balance").andExpect(status().is4xxClientError());
        assertNothingChanged(clean, 0.0);
    }

    // Real name: A zero or negative waiver amount, or a missing amount, is rejected and nothing changes
    @Test
    void check_09() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "0", "none").andExpect(status().is4xxClientError());
        waiveTry(member, "-1.00", "negative").andExpect(status().is4xxClientError());
        waiveRaw(member, "{\"reason\":\"no amount\"}").andExpect(status().is4xxClientError());
        assertNothingChanged(member, 15.0);
    }

    // Real name: A waiver amount with more than 2 decimal places is rejected and nothing changes
    @Test
    void check_10() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "1.005", "too precise").andExpect(status().is4xxClientError());
        waiveTry(member, "0.001", "too precise").andExpect(status().is4xxClientError());
        assertNothingChanged(member, 15.0);
    }

    // Real name: A blank, whitespace-only or missing reason is rejected and nothing changes
    @Test
    void check_11() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "1.00", "").andExpect(status().is4xxClientError());
        waiveTry(member, "1.00", "   ").andExpect(status().is4xxClientError());
        waiveRaw(member, "{\"amount\":1.00}").andExpect(status().is4xxClientError());
        assertNothingChanged(member, 15.0);
    }

    // Real name: A reason of exactly 200 characters is accepted while 201 characters is rejected without any change
    @Test
    void check_12() throws Exception {
        long member = memberOwing15();
        waiveTry(member, "1.00", "x".repeat(201)).andExpect(status().is4xxClientError());
        assertNothingChanged(member, 15.0);
        waiveTry(member, "1.00", "y".repeat(200)).andExpect(status().isCreated());
        assertBalance(member, 14.0);
        assertWaiverCount(member, 1);
    }

    // Real name: The waiver list is newest first and each entry carries id, memberId, amount, reason and waivedAt
    @Test
    void check_13() throws Exception {
        long member = memberOwing15();
        waive(member, "1.00", "first");
        now = now.plusSeconds(60);
        waive(member, "2.00", "second");
        mvc.perform(get("/members/{memberId}/waivers", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].reason").value("second"))
                .andExpect(jsonPath("$[0].amount").value(2.0))
                .andExpect(jsonPath("$[1].reason").value("first"))
                .andExpect(jsonPath("$[1].amount").value(1.0))
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[1].id").exists())
                .andExpect(jsonPath("$[0].memberId").value(member))
                .andExpect(jsonPath("$[1].memberId").value(member))
                .andExpect(jsonPath("$[0].waivedAt").exists())
                .andExpect(jsonPath("$[1].waivedAt").exists());
    }

    // Real name: A member who never had a waiver gets an empty list with status 200
    @Test
    void check_14() throws Exception {
        long member = createMember();
        mvc.perform(get("/members/{memberId}/waivers", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    // Real name: The waiver time is taken from the library clock
    @Test
    void check_15() throws Exception {
        long member = memberOwing15();
        now = START.plusSeconds(3600);
        String body = waiveTry(member, "1.00", "clock").andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        Matcher m = Pattern.compile("\"waivedAt\":\"([^\"]+)\"").matcher(body);
        assertTrue(m.find(), "waivedAt should be an ISO-8601 string in: " + body);
        assertEquals(START.plusSeconds(3600), Instant.parse(m.group(1)),
                "waivedAt should be the current time of the Clock bean");
        now = START.plusSeconds(7200);
        waive(member, "1.00", "clock again");
        String list = mvc.perform(get("/members/{memberId}/waivers", member)).andReturn().getResponse()
                .getContentAsString();
        Matcher all = Pattern.compile("\"waivedAt\":\"([^\"]+)\"").matcher(list);
        assertTrue(all.find(), "list should contain waivedAt: " + list);
        assertEquals(START.plusSeconds(7200), Instant.parse(all.group(1)),
                "newest waiver listed first should carry the later clock time");
    }

    // Real name: A member whose membership has expired can still receive a waiver that lowers the balance
    @Test
    void check_16() throws Exception {
        long member = memberOwing15();
        now = START.plusSeconds(400L * 86400);
        mvc.perform(get("/members/{memberId}", member)).andExpect(jsonPath("$.blocked").value(true));
        waive(member, "10.01", "closed while expired");
        assertBalance(member, 4.99);
        assertWaiverCount(member, 1);
    }

    // Real name: Waivers never appear in the payment list and payments never appear in the waiver list
    @Test
    void check_17() throws Exception {
        long member = memberOwing15();
        waive(member, "3.00", "closed");
        mvc.perform(get("/members/{memberId}/payments", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        pay(member, "2.00");
        mvc.perform(get("/members/{memberId}/payments", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(2.0));
        mvc.perform(get("/members/{memberId}/waivers", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(3.0));
        assertBalance(member, 10.0);
    }

    // Real name: Waivers and payments together count against the balance so their sum can never exceed it
    @Test
    void check_18() throws Exception {
        long member = memberOwing15();
        pay(member, "10.00");
        waiveTry(member, "5.01", "too much").andExpect(status().is4xxClientError());
        assertBalance(member, 5.0);
        assertWaiverCount(member, 0);
        waive(member, "2.00", "closed");
        payTry(member, "3.01").andExpect(status().is4xxClientError());
        pay(member, "3.00");
        assertBalance(member, 0.0);
        waiveTry(member, "0.01", "nothing left").andExpect(status().is4xxClientError());
        assertWaiverCount(member, 1);
    }

    // Real name: A member with recorded waivers can still be removed
    @Test
    void check_19() throws Exception {
        long member = memberOwing15();
        waive(member, "4.00", "closed");
        mvc.perform(delete("/members/{memberId}", member)).andExpect(status().isNoContent());
        mvc.perform(get("/members/{memberId}", member)).andExpect(status().isNotFound());
    }

    // Real name: A waiver for one member does not change the balance or the waiver list of another member
    @Test
    void check_20() throws Exception {
        long a = memberOwing15();
        long b = memberOwing15();
        waive(a, "4.00", "closed");
        assertBalance(a, 11.0);
        assertBalance(b, 15.0);
        assertWaiverCount(a, 1);
        assertWaiverCount(b, 0);
    }

    // Real name: A waiver leaves the fees recorded on the member's loans unchanged
    @Test
    void check_21() throws Exception {
        long member = memberOwing15();
        waive(member, "15.00", "all forgiven");
        mvc.perform(get("/members/{memberId}/loans", member)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].replacementFee").value(15.0))
                .andExpect(jsonPath("$[0].lost").value(true));
    }

    // Real name: Waiving the whole balance does not unblock a member who still has an overdue copy
    @Test
    void check_22() throws Exception {
        long member = createMember();
        long lostCopy = createCopy();
        long lateCopy = createCopy();
        checkout(lostCopy, member, 1);
        checkout(lateCopy, member, 1);
        lose(lostCopy);
        now = START.plusSeconds(2L * 86400);
        waive(member, "15.00", "closed");
        assertBalance(member, 0.0);
        mvc.perform(get("/members/{memberId}", member)).andExpect(jsonPath("$.blocked").value(true));
        checkoutRaw(createCopy(), member, 14).andExpect(status().isConflict());
    }
}
