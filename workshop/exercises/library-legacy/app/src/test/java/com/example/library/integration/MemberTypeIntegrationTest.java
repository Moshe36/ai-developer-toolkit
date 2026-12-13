package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class MemberTypeIntegrationTest {

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper mapper;

    private ResultActions postMember(String typeJson) throws Exception {
        return mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + UUID.randomUUID() + "@example.com\"" + typeJson + "}"));
    }

    private long createId(String typeJson) throws Exception {
        String body = postMember(typeJson).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return mapper.readTree(body).get("id").asLong();
    }

    @Test
    void typeDefaultsToStandard() throws Exception {
        postMember("").andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("STANDARD"));
    }

    @Test
    void typeIsStoredAndShownEverywhere() throws Exception {
        long id = createId(",\"type\":\"SENIOR\"");

        mvc.perform(get("/members/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.type").value("SENIOR"));
        mvc.perform(get("/members")).andExpect(status().isOk());
    }

    @Test
    void unknownTypeIsValidationError() throws Exception {
        postMember(",\"type\":\"VIP\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("type"));
        postMember(",\"type\":\"staff\"").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("type"));
    }

    @Test
    void editChangesTypeAndOmittingItResetsToStandard() throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        String created = mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + email + "\",\"type\":\"STAFF\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("STAFF")).andReturn()
                .getResponse().getContentAsString();
        long id = mapper.readTree(created).get("id").asLong();

        mvc.perform(put("/members/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + email + "\",\"type\":\"SENIOR\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value("SENIOR"));
        mvc.perform(put("/members/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value("STANDARD"));
        mvc.perform(put("/members/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"" + email + "\",\"type\":\"VIP\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.field").value("type"));
        mvc.perform(get("/members/" + id)).andExpect(jsonPath("$.type").value("STANDARD"));
    }
}
