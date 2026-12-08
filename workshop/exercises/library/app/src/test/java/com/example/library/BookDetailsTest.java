package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Year;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = ClassMode.AFTER_CLASS)
class BookDetailsTest {

    @Autowired
    private MockMvc mvc;

    private ResultActions createBook(String extraJson) throws Exception {
        return mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"" + extraJson + "}"));
    }

    @Test
    void bookWithIsbnAndYearIsStoredAndListed() throws Exception {
        createBook(",\"isbn\":\"978-0-306-40615-7\",\"publicationYear\":1965")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("9780306406157"))
                .andExpect(jsonPath("$.publicationYear").value(1965));
        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.isbn=='9780306406157')].publicationYear").value(1965));
    }

    @Test
    void searchMatchesPartialCaseInsensitiveAndEmptyOnNoMatch() throws Exception {
        createBook("").andExpect(status().isCreated());
        mvc.perform(get("/books").param("search", "HERB")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"));
        mvc.perform(get("/books").param("search", "zzzz")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void isbn10IsAcceptedWithCheckDigitX() throws Exception {
        createBook(",\"isbn\":\"0-8044-2957 X\"").andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("080442957X"));
    }

    @Test
    void bookWithoutDetailsStillWorks() throws Exception {
        createBook("").andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").doesNotExist())
                .andExpect(jsonPath("$.publicationYear").doesNotExist());
        createBook("").andExpect(status().isCreated());
    }

    @Test
    void invalidIsbnIsRejected() throws Exception {
        for (String bad : new String[] { "123", "9780306406158", "abcdefghij", "" }) {
            createBook(",\"isbn\":\"" + bad + "\"").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("isbn"));
        }
    }

    @Test
    void invalidYearIsRejected() throws Exception {
        int future = Year.now().getValue() + 1;
        for (String bad : new String[] { "999", "12345", "0", String.valueOf(future) }) {
            createBook(",\"publicationYear\":" + bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("publicationYear"));
        }
        createBook(",\"publicationYear\":" + Year.now().getValue()).andExpect(status().isCreated());
    }

    @Test
    void duplicateIsbnIsConflict() throws Exception {
        createBook(",\"isbn\":\"0306406152\"").andExpect(status().isCreated());
        createBook(",\"isbn\":\"0-306-40615-2\"").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("isbn"));
    }
}
