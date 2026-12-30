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

@SpringBootTest
@AutoConfigureMockMvc
@Import(FixedClockConfig.class)
class BookSearchIntegrationTest {

    @Autowired
    MockMvc mvc;

    private void book(String title, String author) throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"" + title + "\",\"author\":\"" + author + "\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void searchMatchesTitleOrAuthorPartiallyIgnoringCase() throws Exception {
        book("Searchable Dune", "Zebulon Herbertson");
        book("Neuromancer", "William Gibson");

        mvc.perform(get("/books").param("search", "HERBERTS")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Searchable Dune"));
        mvc.perform(get("/books").param("search", "neuro")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author").value("William Gibson"));
    }

    @Test
    void noMatchIsEmptyListAndBlankSearchReturnsEverything() throws Exception {
        book("Blank Search Book", "Someone");

        mvc.perform(get("/books").param("search", "no-such-book-xyz")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/books").param("search", "  ")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title=='Blank Search Book')]").exists());
        mvc.perform(get("/books")).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.title=='Blank Search Book')]").exists());
    }

    @Test
    void plainListingIsOrderedByIdLikeSearch() throws Exception {
        book("Order Book C", "Order Author");
        book("Order Book A", "Order Author");
        book("Order Book B", "Order Author");

        for (org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request : java.util.List.of(
                get("/books"), get("/books").param("search", "  "))) {
            String body = mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse()
                    .getContentAsString();
            java.util.List<Long> ids = new java.util.ArrayList<>();
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"id\":(\\d+)").matcher(body);
            while (m.find()) {
                ids.add(Long.parseLong(m.group(1)));
            }
            org.assertj.core.api.Assertions.assertThat(ids).hasSizeGreaterThanOrEqualTo(3).isSorted();
        }
    }

    @Test
    void likeWildcardsInTheTermAreTakenLiterally() throws Exception {
        book("Wild Card Book", "Percent Author");

        mvc.perform(get("/books").param("search", "%")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mvc.perform(get("/books").param("search", "w_ld")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
