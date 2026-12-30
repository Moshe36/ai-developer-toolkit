package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class PaymentConcurrencyIntegrationTest {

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
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json)).andReturn()
                .getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    @Test
    void racingPaymentsCannotTogetherExceedTheBalance() throws Exception {
        long memberId = createId("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long copyId = createId("/books/" + bookId + "/copies", "{}");
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + ",\"loanDays\":1}"));
        clock.set(FixedClockConfig.NOW.plus(Duration.ofDays(5)));
        mvc.perform(post("/copies/" + copyId + "/return"));

        int racers = 4;
        ExecutorService pool = Executors.newFixedThreadPool(racers);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> results = new ArrayList<>();
        for (int i = 0; i < racers; i++) {
            Callable<Integer> pay = () -> {
                start.await();
                return mvc.perform(post("/members/" + memberId + "/payments").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":0.60}")).andReturn().getResponse().getStatus();
            };
            results.add(pool.submit(pay));
        }
        start.countDown();
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> result : results) {
            statuses.add(result.get());
        }
        pool.shutdown();

        assertThat(statuses).containsOnly(201, 409);
        assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
        assertThat(payments.sumAmountByMemberId(memberId)).isEqualByComparingTo(new BigDecimal("0.60"));
        String member = mvc.perform(get("/members/" + memberId)).andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(member).get("balance").decimalValue()).isEqualByComparingTo("0.40");
    }
}
