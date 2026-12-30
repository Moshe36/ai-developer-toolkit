package com.example.library.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
class BookDetailsIntegrationTest {

    @Autowired
    MockMvc mvc;

    private ResultActions postBook(String json) throws Exception {
        return mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void isbnIsReturnedWithoutHyphensAndYearIsStored() throws Exception {
        postBook("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"978-0-306-40615-7\",\"publicationYear\":1965}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("9780306406157"))
                .andExpect(jsonPath("$.publicationYear").value(1965));

        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.isbn=='9780306406157')].publicationYear").value(1965));
    }

    @Test
    void booksWithoutIsbnOrYearReturnNulls() throws Exception {
        postBook("{\"title\":\"Plain\",\"author\":\"Anon\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").isEmpty())
                .andExpect(jsonPath("$.publicationYear").isEmpty());
        postBook("{\"title\":\"Plain 2\",\"author\":\"Anon\"}").andExpect(status().isCreated());
    }

    @Test
    void duplicateIsbnIsConflictEvenWithDifferentFormatting() throws Exception {
        postBook("{\"title\":\"A\",\"author\":\"B\",\"isbn\":\"0-306-40615-2\"}").andExpect(status().isCreated());

        postBook("{\"title\":\"C\",\"author\":\"D\",\"isbn\":\"0306406152\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("isbn"));
    }

    @Test
    void invalidIsbnAndYearAreRejected() throws Exception {
        postBook("{\"title\":\"A\",\"author\":\"B\",\"isbn\":\"123\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("isbn"));
        postBook("{\"title\":\"A\",\"author\":\"B\",\"publicationYear\":2027}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("publicationYear"));
        postBook("{\"title\":\"A\",\"author\":\"B\",\"publicationYear\":2026}").andExpect(status().isCreated());
    }
}
