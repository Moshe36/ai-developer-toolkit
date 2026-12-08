package com.example.library;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicInteger;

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

    static final Instant BASE = Instant.parse("2031-03-15T10:00:00Z");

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

    static volatile Instant now = BASE;
    static final AtomicInteger counter = new AtomicInteger();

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

    private ResultActions checkout(long copy, long member, int days) throws Exception {
        return mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + ",\"loanDays\":" + days + "}"));
    }

    // Member whose balance is 0.25 * daysOverdue (late fee on a one-day loan, returned late).
    private long memberOwing(int daysOverdue, String expiresAtJson) throws Exception {
        now = BASE;
        String email = "hidden" + counter.incrementAndGet() + "@example.com";
        String extra = expiresAtJson == null ? "" : ",\"expiresAt\":\"" + expiresAtJson + "\"";
        long member = create("/members", "{\"name\":\"Pat\",\"email\":\"" + email + "\"" + extra + "}");
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member, 1).andExpect(status().isOk());
        now = BASE.plusSeconds((1L + daysOverdue) * 86400 + 5);
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        return member;
    }

    private long memberOwing(int daysOverdue) throws Exception {
        return memberOwing(daysOverdue, null);
    }

    private long freshMember() throws Exception {
        now = BASE;
        return create("/members",
                "{\"name\":\"Fresh\",\"email\":\"hidden" + counter.incrementAndGet() + "@example.com\"}");
    }

    private ResultActions waive(long member, String amount, String reason) throws Exception {
        return mvc.perform(post("/members/" + member + "/waivers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + ",\"reason\":\"" + reason + "\"}"));
    }

    private ResultActions pay(long member, String amount) throws Exception {
        return mvc.perform(post("/members/" + member + "/payments").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":" + amount + "}"));
    }

    interface Body {
        void run() throws Exception;
    }

    private static void run(String expectation, Body body) throws Exception {
        try {
            body.run();
        } catch (AssertionError e) {
            throw new AssertionError("Expected: " + expectation + ". Actual problem: " + e.getMessage(), e);
        }
    }

    private void balanceIs(long member, double expected, String why) throws Exception {
        try {
            mvc.perform(get("/members/" + member)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.balance").value(org.hamcrest.Matchers.closeTo(expected, 0.0001)));
        } catch (AssertionError e) {
            throw new AssertionError("Balance wrong: " + why + ". " + e.getMessage(), e);
        }
    }

    private void waiverCountIs(long member, int count, String why) throws Exception {
        try {
            mvc.perform(get("/members/" + member + "/waivers")).andExpect(status().isOk())
                    .andExpect(jsonPath("$.length()").value(count));
        } catch (AssertionError e) {
            throw new AssertionError("Waiver list wrong: " + why + " (expected " + count + " entries). "
                    + e.getMessage(), e);
        }
    }

    // Real name: A partial waiver is accepted, echoes member, amount and reason, and lowers the member's balance by that amount.
    @Test
    void check_01() throws Exception {
        run("A partial waiver is accepted, echoes member, amount and reason, and lowers the member's balance by that amount.", () -> {
        long member = memberOwing(3); // 0.75
        waive(member, "0.25", "Library closure").andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.memberId").value(member))
                .andExpect(jsonPath("$.amount").value(0.25))
                .andExpect(jsonPath("$.reason").value("Library closure"));
        balanceIs(member, 0.50, "waiving 0.25 of 0.75 should leave a balance of 0.50");
        mvc.perform(get("/members/" + member + "/waivers")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(0.25))
                .andExpect(jsonPath("$[0].reason").value("Library closure"))
                .andExpect(jsonPath("$[0].memberId").value(member));
        });
    }

    // Real name: Waiving exactly the whole balance is allowed and brings the balance to zero.
    @Test
    void check_02() throws Exception {
        run("Waiving exactly the whole balance is allowed and brings the balance to zero.", () -> {
        long member = memberOwing(3);
        waive(member, "0.75", "Copy found").andExpect(status().is2xxSuccessful());
        balanceIs(member, 0.0, "waiving the full 0.75 should leave a balance of 0");
        });
    }

    // Real name: A waiver larger than the current balance is rejected with 409 and leaves no record and no balance change.
    @Test
    void check_03() throws Exception {
        run("A waiver larger than the current balance is rejected with 409 and leaves no record and no balance change.", () -> {
        long member = memberOwing(3);
        waive(member, "0.76", "Too much").andExpect(status().isConflict());
        waiverCountIs(member, 0, "a rejected waiver must not be recorded");
        balanceIs(member, 0.75, "a rejected waiver must not change the balance");
        });
    }

    // Real name: A member with no balance cannot have anything waived (409) and nothing is recorded.
    @Test
    void check_04() throws Exception {
        run("A member with no balance cannot have anything waived (409) and nothing is recorded.", () -> {
        long member = freshMember();
        waive(member, "0.01", "Nothing owed").andExpect(status().isConflict());
        waiverCountIs(member, 0, "no waiver should exist for a member who owes nothing");
        balanceIs(member, 0.0, "balance of a member with no fees must stay 0 (never negative)");
        });
    }

    // Real name: Zero, negative, missing and over-precise (more than 2 decimals) amounts are rejected with 400 and change nothing.
    @Test
    void check_05() throws Exception {
        run("Zero, negative, missing and over-precise (more than 2 decimals) amounts are rejected with 400 and change nothing.", () -> {
        long member = memberOwing(3);
        for (String amount : new String[] { "0", "-1", "-0.25", "0.001", "0.255" }) {
            waive(member, amount, "Bad amount").andExpect(status().isBadRequest());
        }
        mvc.perform(post("/members/" + member + "/waivers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"No amount\"}")).andExpect(status().isBadRequest());
        waiverCountIs(member, 0, "invalid waivers must not be recorded");
        balanceIs(member, 0.75, "invalid waivers must not change the balance");
        });
    }

    // Real name: A missing, empty or blank reason is rejected with 400 and nothing is recorded.
    @Test
    void check_06() throws Exception {
        run("A missing, empty or blank reason is rejected with 400 and nothing is recorded.", () -> {
        long member = memberOwing(3);
        waive(member, "0.25", "").andExpect(status().isBadRequest());
        waive(member, "0.25", "   ").andExpect(status().isBadRequest());
        mvc.perform(post("/members/" + member + "/waivers").contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.25}")).andExpect(status().isBadRequest());
        waiverCountIs(member, 0, "waivers without a reason must not be recorded");
        balanceIs(member, 0.75, "waivers without a reason must not change the balance");
        });
    }

    // Real name: A reason of exactly 200 characters is accepted while 201 characters is rejected with 400.
    @Test
    void check_07() throws Exception {
        run("A reason of exactly 200 characters is accepted while 201 characters is rejected with 400.", () -> {
        long member = memberOwing(3);
        waive(member, "0.25", "x".repeat(201)).andExpect(status().isBadRequest());
        waiverCountIs(member, 0, "a 201-character reason must not be recorded");
        waive(member, "0.25", "x".repeat(200)).andExpect(status().is2xxSuccessful());
        waiverCountIs(member, 1, "a 200-character reason must be accepted and recorded");
        });
    }

    // Real name: Amounts with one or two decimals and whole numbers are accepted as valid.
    @Test
    void check_08() throws Exception {
        run("Amounts with one or two decimals and whole numbers are accepted as valid.", () -> {
        long member = memberOwing(8); // 2.00
        waive(member, "0.5", "One decimal").andExpect(status().is2xxSuccessful());
        waive(member, "0.25", "Two decimals").andExpect(status().is2xxSuccessful());
        waive(member, "1", "Whole number").andExpect(status().is2xxSuccessful());
        balanceIs(member, 0.25, "2.00 minus waivers of 0.5, 0.25 and 1 should be 0.25");
        });
    }

    // Real name: Waiving a little from a balance of exactly 5.00 unblocks the member, who can then check out.
    @Test
    void check_09() throws Exception {
        run("Waiving a little from a balance of exactly 5.00 unblocks the member, who can then check out.", () -> {
        long member = memberOwing(20); // 5.00
        long book = create("/books", "{\"title\":\"T2\",\"author\":\"A2\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member, 5).andExpect(status().isConflict());
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        waive(member, "0.01", "Rounding").andExpect(status().is2xxSuccessful());
        balanceIs(member, 4.99, "5.00 minus 0.01 should be 4.99");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(false));
        checkout(copy, member, 5).andExpect(status().isOk());
        });
    }

    // Real name: A waiver that leaves the balance still at 5.00 or more does not unblock the member.
    @Test
    void check_10() throws Exception {
        run("A waiver that leaves the balance still at 5.00 or more does not unblock the member.", () -> {
        long member = memberOwing(24); // 6.00
        long book = create("/books", "{\"title\":\"T3\",\"author\":\"A3\"}");
        long copy = create("/books/" + book + "/copies", "");
        waive(member, "0.50", "Partial").andExpect(status().is2xxSuccessful());
        balanceIs(member, 5.50, "6.00 minus 0.50 should be 5.50");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        checkout(copy, member, 5).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_FEE_LIMIT_REACHED"));
        });
    }

    // Real name: The member summary shows the balance lowered by waivers.
    @Test
    void check_11() throws Exception {
        run("The member summary shows the balance lowered by waivers.", () -> {
        long member = memberOwing(3);
        waive(member, "0.30", "Closure").andExpect(status().is2xxSuccessful());
        mvc.perform(get("/members/" + member + "/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(0.45));
        });
    }

    // Real name: A waiver does not appear in the member's payment history, while a real payment still does.
    @Test
    void check_12() throws Exception {
        run("A waiver does not appear in the member's payment history, while a real payment still does.", () -> {
        long member = memberOwing(8); // 2.00
        waive(member, "0.50", "Closure").andExpect(status().is2xxSuccessful());
        mvc.perform(get("/members/" + member + "/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        pay(member, "0.25").andExpect(status().isCreated());
        waive(member, "0.25", "Again").andExpect(status().is2xxSuccessful());
        mvc.perform(get("/members/" + member + "/payments")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(0.25));
        waiverCountIs(member, 2, "payments must not appear in the waiver list");
        });
    }

    // Real name: Payments and waivers together can never exceed the fees: after paying part, a waiver above the rest is refused, and the rest can be waived.
    @Test
    void check_13() throws Exception {
        run("Payments and waivers together can never exceed the fees: after paying part, a waiver above the rest is refused, and the rest can be waived.", () -> {
        long member = memberOwing(3); // 0.75
        pay(member, "0.50").andExpect(status().isCreated());
        waive(member, "0.30", "Too much after payment").andExpect(status().isConflict());
        waive(member, "0.25", "Exactly the rest").andExpect(status().is2xxSuccessful());
        balanceIs(member, 0.0, "0.75 minus payment 0.50 minus waiver 0.25 should be 0");
        waive(member, "0.01", "Below zero").andExpect(status().isConflict());
        pay(member, "0.01").andExpect(status().isConflict());
        balanceIs(member, 0.0, "balance must never go below zero");
        });
    }

    // Real name: After a waiver, a payment larger than the remaining balance is refused with 409, and the remaining balance can still be paid.
    @Test
    void check_14() throws Exception {
        run("After a waiver, a payment larger than the remaining balance is refused with 409, and the remaining balance can still be paid.", () -> {
        long member = memberOwing(3); // 0.75
        waive(member, "0.50", "Closure").andExpect(status().is2xxSuccessful());
        pay(member, "0.30").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"));
        pay(member, "0.25").andExpect(status().isCreated());
        balanceIs(member, 0.0, "0.75 minus waiver 0.50 minus payment 0.25 should be 0");
        });
    }

    // Real name: A member's waivers are listed newest first, and a member without waivers gets an empty list.
    @Test
    void check_15() throws Exception {
        run("A member's waivers are listed newest first, and a member without waivers gets an empty list.", () -> {
        long member = memberOwing(8); // 2.00
        long other = freshMember();
        mvc.perform(get("/members/" + other + "/waivers")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        now = now.plusSeconds(60);
        waive(member, "0.10", "first").andExpect(status().is2xxSuccessful());
        now = now.plusSeconds(60);
        waive(member, "0.20", "second").andExpect(status().is2xxSuccessful());
        now = now.plusSeconds(60);
        waive(member, "0.30", "third").andExpect(status().is2xxSuccessful());
        mvc.perform(get("/members/" + member + "/waivers")).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].reason").value("third"))
                .andExpect(jsonPath("$[1].reason").value("second"))
                .andExpect(jsonPath("$[2].reason").value("first"));
        });
    }

    // Real name: A waiver for one member does not change another member's balance or waiver list.
    @Test
    void check_16() throws Exception {
        run("A waiver for one member does not change another member's balance or waiver list.", () -> {
        long member = memberOwing(3);
        long other = memberOwing(3);
        waive(member, "0.25", "Only for the first").andExpect(status().is2xxSuccessful());
        balanceIs(other, 0.75, "another member's balance must not change");
        waiverCountIs(other, 0, "another member must not see this waiver");
        waiverCountIs(member, 1, "the waived member must see exactly one waiver");
        });
    }

    // Real name: A member whose membership has expired can still be granted a waiver.
    @Test
    void check_17() throws Exception {
        run("A member whose membership has expired can still be granted a waiver.", () -> {
        long member = memberOwing(3, "2031-04-14T10:00:00Z"); // 0.75
        now = BASE.plusSeconds(40L * 86400);
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(true));
        waive(member, "0.25", "Expired but forgiven").andExpect(status().is2xxSuccessful());
        balanceIs(member, 0.50, "waiver for an expired member should lower the balance");
        });
    }

    // Real name: Waiving for a member who was removed (or never existed) fails with 404 after waivers worked for them before.
    @Test
    void check_18() throws Exception {
        run("Waiving for a member who was removed (or never existed) fails with 404 after waivers worked for them before.", () -> {
        long member = memberOwing(3);
        waive(member, "0.25", "Before removal").andExpect(status().is2xxSuccessful());
        mvc.perform(delete("/members/" + member)).andExpect(status().is2xxSuccessful());
        waive(member, "0.25", "After removal").andExpect(status().isNotFound());
        waive(999999, "0.25", "Unknown member").andExpect(status().isNotFound());
        });
    }

    // Real name: A recorded waiver cannot be edited or deleted through the API.
    @Test
    void check_19() throws Exception {
        run("A recorded waiver cannot be edited or deleted through the API.", () -> {
        long member = memberOwing(3);
        waive(member, "0.25", "Permanent").andExpect(status().is2xxSuccessful());
        String body = mvc.perform(get("/members/" + member + "/waivers")).andReturn().getResponse()
                .getContentAsString();
        String id = body.replaceAll(".*?\"id\":(\\d+).*", "$1");
        mvc.perform(delete("/members/" + member + "/waivers/" + id)).andExpect(status().is4xxClientError());
        mvc.perform(put("/members/" + member + "/waivers/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"amount\":0.10,\"reason\":\"Changed\"}")).andExpect(status().is4xxClientError());
        mvc.perform(get("/members/" + member + "/waivers")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].amount").value(0.25))
                .andExpect(jsonPath("$[0].reason").value("Permanent"));
        });
    }

    // Real name: A waiver leaves the member's loan records and their late fee untouched; only the balance changes.
    @Test
    void check_20() throws Exception {
        run("A waiver leaves the member's loan records and their late fee untouched; only the balance changes.", () -> {
        long member = memberOwing(3);
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$[0].lateFee").value(0.75));
        waive(member, "0.75", "Everything").andExpect(status().is2xxSuccessful());
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lateFee").value(0.75));
        balanceIs(member, 0.0, "the balance should be fully waived");
        });
    }

    // Real name: A lost-copy replacement fee can be partly waived, which lowers the balance and unblocks the member, while the loan keeps its 15.00 fee.
    @Test
    void check_21() throws Exception {
        run("A lost-copy replacement fee can be partly waived, which lowers the balance and unblocks the member, while the loan keeps its 15.00 fee.", () -> {
        now = BASE;
        long member = freshMember();
        long book = create("/books", "{\"title\":\"Lost\",\"author\":\"L\"}");
        long copy = create("/books/" + book + "/copies", "");
        checkout(copy, member, 14).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copy + "/lost")).andExpect(status().is2xxSuccessful());
        balanceIs(member, 15.0, "a lost copy should add a 15.00 replacement fee");
        waive(member, "15.01", "Too much").andExpect(status().isConflict());
        waive(member, "10.50", "Copy turned up").andExpect(status().is2xxSuccessful());
        balanceIs(member, 4.50, "15.00 minus 10.50 should be 4.50");
        mvc.perform(get("/members/" + member)).andExpect(jsonPath("$.blocked").value(false));
        mvc.perform(get("/members/" + member + "/loans")).andExpect(jsonPath("$[0].replacementFee").value(15.0));
        });
    }

    // Real name: The waiver's recorded time comes from the application clock (its response contains the clock's date).
    @Test
    void check_22() throws Exception {
        run("The waiver's recorded time comes from the application clock (its response contains the clock's date).", () -> {
        long member = memberOwing(3); // clock is now 2031-03-19
        waive(member, "0.25", "Clock").andExpect(status().is2xxSuccessful());
        String body = mvc.perform(get("/members/" + member + "/waivers")).andReturn().getResponse()
                .getContentAsString();
        assertTrue(body.contains("2031-03-19"),
                "Expected the waiver to carry a timestamp from the application clock (2031-03-19) but got: " + body);
        });
    }
}

