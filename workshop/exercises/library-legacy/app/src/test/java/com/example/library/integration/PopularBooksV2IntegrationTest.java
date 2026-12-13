package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import com.example.library.popular.PopularBooksProcessor;
import com.example.library.popular.PopularBooksProcessorV2;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
@TestPropertySource(properties = "library.popular.v2-enabled=true")
class PopularBooksV2IntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    MutableClock clock;

    @Autowired
    ApplicationContext context;

    @BeforeEach
    void setDay() {
        clock.set(Instant.parse("2041-06-15T09:00:00Z"));
    }

    @AfterEach
    void resetClock() {
        clock.set(FixedClockConfig.NOW);
    }

    private long create(String path, String body) throws Exception {
        String response = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(response).get("id").asLong();
    }

    private long member() throws Exception {
        return create("/members", "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    private void checkout(long copyId, long memberId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
    }

    @Test
    void theV2ProcessorIsTheActiveBean() {
        assertThat(context.getBeansOfType(PopularBooksProcessorV2.class)).hasSize(1);
        assertThat(context.getBeansOfType(PopularBooksProcessor.class)).isEmpty();
    }

    @Test
    void reportsLoansAndQueuesAsOnTheLegacyPath() throws Exception {
        long ada = member();
        long bob = member();
        long dune = create("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long duneCopy = create("/books/" + dune + "/copies", "{}");
        checkout(duneCopy, ada);
        mvc.perform(post("/books/" + dune + "/reservations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + bob + "}")).andExpect(status().isCreated());
        long emma = create("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
        long emmaCopy = create("/books/" + emma + "/copies", "{}");
        checkout(emmaCopy, ada);
        mvc.perform(post("/copies/" + emmaCopy + "/return")).andExpect(status().isOk());
        create("/books", "{\"title\":\"Never borrowed\",\"author\":\"Nobody\"}");

        mvc.perform(get("/books/popular")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].title").value("Dune")).andExpect(jsonPath("$[0].loanCount").value(1))
                .andExpect(jsonPath("$[0].reservationsWaiting").value(1))
                .andExpect(jsonPath("$[1].title").value("Emma"))
                .andExpect(jsonPath("$[1].reservationsWaiting").value(0));
        mvc.perform(get("/books/popular?start=2041-06-16")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("start"));
        mvc.perform(get("/books/popular?start=2041-06-16&end=2041-06-20")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
