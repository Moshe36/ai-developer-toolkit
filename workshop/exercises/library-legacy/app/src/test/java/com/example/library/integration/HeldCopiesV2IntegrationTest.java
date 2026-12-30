package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
@org.springframework.test.context.TestPropertySource(properties = "library.pickup.v2-enabled=true")
class HeldCopiesV2IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    org.springframework.context.ApplicationContext context;

    @BeforeEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long create(String path, String body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private long member(String name) throws Exception {
        return create("/members", "{\"name\":\"" + name + "\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    /** A book with one copy, borrowed and returned while {@code waiting} was queued; returns the copy id. */
    private long heldCopy(String title, long waiting) throws Exception {
        long bookId = create("/books", "{\"title\":\"" + title + "\",\"author\":\"A\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member("Borrower") + "}")).andExpect(status().isOk());
        mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + waiting + "}")).andExpect(status().isCreated());
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());
        return copyId;
    }

    @Test
    void onlyTheV2ProcessorIsActive() {
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(com.example.library.pickup.HeldCopiesProcessorV2.class)).hasSize(1);
        org.assertj.core.api.Assertions.assertThat(context.getBeansOfType(com.example.library.pickup.HeldCopiesProcessor.class)).isEmpty();
    }

    @Test
    void listsHeldCopiesSoonestExpiryFirst() throws Exception {
        String title = "Held-" + UUID.randomUUID();
        long ada = member("Ada Lovelace");
        long first = heldCopy(title, ada);
        clock.set(FixedClockConfig.NOW.plus(Duration.ofHours(1)));
        long bob = member("Bob");
        long second = heldCopy(title, bob);

        String path = "$[?(@.bookTitle=='" + title + "')]";
        mvc.perform(get("/copies/held")).andExpect(status().isOk())
                .andExpect(jsonPath(path + ".copyId")
                        .value(Matchers.contains((int) first, (int) second)))
                .andExpect(jsonPath(path + ".memberId").value(Matchers.contains((int) ada, (int) bob)))
                .andExpect(jsonPath(path + ".memberName").value(Matchers.contains("Ada Lovelace", "Bob")))
                .andExpect(jsonPath(path + ".holdExpiresAt")
                        .value(Matchers.contains("2026-12-06T08:51:55Z", "2026-12-06T09:51:55Z")));
    }

    @Test
    void expiredHoldIsNotListedWhenNobodyElseWaits() throws Exception {
        String title = "Expiring-" + UUID.randomUUID();
        heldCopy(title, member("Ada Lovelace"));

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(3)));

        String path = "$[?(@.bookTitle=='" + title + "')]";
        mvc.perform(get("/copies/held")).andExpect(status().isOk())
                .andExpect(jsonPath(path).value(Matchers.empty()));
    }

    @Test
    void expiredHoldIsChainedToTheNextWaitingMemberWhoIsListed() throws Exception {
        String title = "Chained-" + UUID.randomUUID();
        long ada = member("Ada Lovelace");
        long bob = member("Bob");
        long bookId = create("/books", "{\"title\":\"" + title + "\",\"author\":\"A\"}");
        long copyId = create("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member("Borrower") + "}")).andExpect(status().isOk());
        for (long waiting : new long[] { ada, bob }) {
            mvc.perform(post("/books/" + bookId + "/reservations").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":" + waiting + "}")).andExpect(status().isCreated());
        }
        mvc.perform(post("/copies/" + copyId + "/return")).andExpect(status().isOk());

        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(4)));

        String path = "$[?(@.bookTitle=='" + title + "')]";
        mvc.perform(get("/copies/held")).andExpect(status().isOk())
                .andExpect(jsonPath(path + ".memberId").value(Matchers.contains((int) bob)))
                .andExpect(jsonPath(path + ".memberName").value(Matchers.contains("Bob")))
                .andExpect(jsonPath(path + ".holdExpiresAt").value(Matchers.contains("2026-12-10T08:51:55Z")));
    }
}

