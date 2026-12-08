package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@AutoConfigureMockMvc
class EditRemoveTest {

    @Autowired
    private MockMvc mvc;

    private long create(String url, String json) throws Exception {
        var request = post(url);
        if (!json.isEmpty()) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        String body = mvc.perform(request).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return Long.parseLong(body.replaceAll(".*?\"id\":(\\d+).*", "$1"));
    }

    @Test
    void editAndDeleteBook() throws Exception {
        long id = create("/books", "{\"title\":\"Dnue\",\"author\":\"X\",\"isbn\":\"9780306406157\"}");
        mvc.perform(put("/books/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"X\",\"isbn\":\"978-0-306-40615-7\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.title").value("Dune"));
        mvc.perform(put("/books/" + id).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"\",\"author\":\"X\"}"))
                .andExpect(status().isBadRequest());
        long other = create("/books", "{\"title\":\"B\",\"author\":\"Y\"}");
        mvc.perform(put("/books/" + other).contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"B\",\"author\":\"Y\",\"isbn\":\"9780306406157\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/books/99999").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"B\",\"author\":\"Y\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/books/" + id + "/copies")).andExpect(status().isCreated());
        mvc.perform(delete("/books/" + id)).andExpect(status().isConflict());
        mvc.perform(delete("/books/" + other)).andExpect(status().isNoContent());
        mvc.perform(delete("/books/" + other)).andExpect(status().isNotFound());
    }

    @Test
    void editAndDeleteMember() throws Exception {
        long a = create("/members", "{\"name\":\"Al\",\"email\":\"edit-a@example.com\"}");
        long b = create("/members", "{\"name\":\"Bo\",\"email\":\"edit-b@example.com\"}");
        mvc.perform(put("/members/" + a).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Alan\",\"email\":\"EDIT-A@example.com\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Alan"));
        mvc.perform(put("/members/" + a).contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Alan\",\"email\":\"edit-b@example.com\"}"))
                .andExpect(status().isConflict());
        mvc.perform(put("/members/99999").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Alan\",\"email\":\"z@example.com\"}"))
                .andExpect(status().isNotFound());

        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long copy = create("/books/" + book + "/copies", "");
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + b + "}")).andExpect(status().isOk());
        mvc.perform(delete("/members/" + b)).andExpect(status().isConflict());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        mvc.perform(delete("/members/" + b)).andExpect(status().isNoContent());
        mvc.perform(delete("/members/" + b)).andExpect(status().isNotFound());
    }
}
