package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.example.library.repository.CopyRepository;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
abstract class AbstractRenewalIntegrationTestBase {

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected ObjectMapper mapper;

    @Autowired
    protected CopyRepository copyRepository;

    protected long postForId(String path, String json) throws Exception {
        String body = mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    protected long createAvailableCopy() throws Exception {
        long bookId = postForId("/books", "{\"title\":\"Emma\",\"author\":\"Jane Austen\"}");
        return postForId("/books/" + bookId + "/copies", "{}");
    }

    protected long createMember() throws Exception {
        return postForId("/members",
                "{\"name\":\"Grace\",\"email\":\"" + UUID.randomUUID() + "@example.com\"}");
    }

    protected long createCheckedOutCopy() throws Exception {
        long copyId = createAvailableCopy();
        mvc.perform(post("/copies/" + copyId + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + createMember() + "}")).andExpect(status().isOk());
        return copyId;
    }

    protected void renewOk(long copyId) throws Exception {
        mvc.perform(post("/copies/" + copyId + "/renew")).andExpect(status().isOk());
    }
}
