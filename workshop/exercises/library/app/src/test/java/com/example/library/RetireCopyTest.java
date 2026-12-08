package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class RetireCopyTest {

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
    void retireRules() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long member = create("/members", "{\"name\":\"Al\",\"email\":\"retire@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");
        long other = create("/books/" + book + "/copies", "");

        mvc.perform(post("/copies/" + other + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + other + "/retire")).andExpect(status().isConflict());

        mvc.perform(post("/copies/" + copy + "/retire")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RETIRED"));
        mvc.perform(post("/copies/" + copy + "/retire")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("COPY_RETIRED"));
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isConflict());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isConflict());
        mvc.perform(post("/copies/99999/retire")).andExpect(status().isNotFound());

        mvc.perform(get("/books/" + book + "/copies")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value("RETIRED"));
        mvc.perform(get("/books/" + book + "/copies?includeRetired=false"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("CHECKED_OUT"));
    }
}
