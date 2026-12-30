package com.example.library.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.library.domain.Copy;
import com.example.library.lending.DisabledOverdueBlockRule;
import com.example.library.lending.MemberOverdueBlockRule;
import com.example.library.repository.CopyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "library.lending.overdue-block.enabled=false")
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class MemberOverdueBlockDisabledIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    CopyRepository copies;

    @Autowired
    MemberOverdueBlockRule rule;

    private long createId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    @Test
    void switchedOffByConfigurationOverdueCopiesDoNotBlock() throws Exception {
        assertThat(rule).isInstanceOf(DisabledOverdueBlockRule.class);
        long bookId = createId("/books", "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}");
        long first = createId("/books/" + bookId + "/copies", "{}");
        long second = createId("/books/" + bookId + "/copies", "{}");
        long memberId = createId("/members",
                "{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
        mvc.perform(post("/copies/" + first + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        Copy copy = copies.findById(first).orElseThrow();
        copy.setDueAt(FixedClockConfig.NOW.minusSeconds(60));
        copies.save(copy);

        mvc.perform(post("/copies/" + second + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + memberId + "}")).andExpect(status().isOk());
        mvc.perform(get("/members/" + memberId)).andExpect(status().isOk()).andExpect(jsonPath("$.blocked").value(false));
    }
}
