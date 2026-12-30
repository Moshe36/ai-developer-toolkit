package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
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
class BookEditRemoveIntegrationTest {

    @Autowired
    MockMvc mvc;

    private final ObjectMapper json = new ObjectMapper();

    private long createBook(String body) throws Exception {
        String response = mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(response);
        return node.get("id").asLong();
    }

    private ResultActions putBook(Object id, String body) throws Exception {
        return mvc.perform(put("/books/" + id).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void editReplacesFieldsAndAllowsKeepingOwnIsbn() throws Exception {
        long id = createBook("{\"title\":\"Dun\",\"author\":\"F. Herbert\",\"isbn\":\"978-1-86197-271-2\",\"publicationYear\":1965}");

        putBook(id, "{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"9781861972712\",\"publicationYear\":1966}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.isbn").value("9781861972712"))
                .andExpect(jsonPath("$.publicationYear").value(1966));

        putBook(id, "{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isbn").isEmpty())
                .andExpect(jsonPath("$.publicationYear").isEmpty());
    }

    @Test
    void editWithIsbnOfAnotherBookIsConflict() throws Exception {
        createBook("{\"title\":\"A\",\"author\":\"B\",\"isbn\":\"9780131103627\"}");
        long other = createBook("{\"title\":\"C\",\"author\":\"D\"}");

        putBook(other, "{\"title\":\"C\",\"author\":\"D\",\"isbn\":\"978-0-13-110362-7\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("isbn"));
    }

    @Test
    void editValidatesLikeCreate() throws Exception {
        long id = createBook("{\"title\":\"A\",\"author\":\"B\"}");

        putBook(id, "{\"title\":\" \",\"author\":\"B\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("title"));
        putBook(id, "{\"title\":\"A\",\"author\":\"B\",\"isbn\":\"123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("isbn"));
        putBook(id, "{\"title\":\"A\",\"author\":\"B\",\"publicationYear\":2027}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("publicationYear"));
    }

    @Test
    void editOrRemoveOfMissingBookIsNotFound() throws Exception {
        putBook(987654, "{\"title\":\"A\",\"author\":\"B\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/books/987654"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(delete("/books/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void removeWorksWithoutCopiesAndFreesTheIsbn() throws Exception {
        long id = createBook("{\"title\":\"A\",\"author\":\"B\",\"isbn\":\"0198526636\"}");

        mvc.perform(delete("/books/" + id)).andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(get("/books/" + id + "/copies")).andExpect(status().isNotFound());
        createBook("{\"title\":\"A2\",\"author\":\"B\",\"isbn\":\"0198526636\"}");
    }

    @Test
    void removeIsRefusedWhileTheBookHasCopies() throws Exception {
        long id = createBook("{\"title\":\"A\",\"author\":\"B\"}");
        mvc.perform(post("/books/" + id + "/copies")).andExpect(status().isCreated());

        mvc.perform(delete("/books/" + id))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOK_HAS_COPIES"))
                .andExpect(jsonPath("$.field").isEmpty());
        mvc.perform(get("/books/" + id + "/copies")).andExpect(status().isOk());
    }
}
