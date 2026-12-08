package com.example.library;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
class LoanHistoryTest {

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

    private void checkout(long copy, long member) throws Exception {
        mvc.perform(post("/copies/" + copy + "/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":" + member + "}")).andExpect(status().isOk());
    }

    @Test
    void historyIsKeptPerMemberAndCopy() throws Exception {
        long book = create("/books", "{\"title\":\"T\",\"author\":\"A\"}");
        long ada = create("/members", "{\"name\":\"Ada\",\"email\":\"hist-ada@example.com\"}");
        long bob = create("/members", "{\"name\":\"Bob\",\"email\":\"hist-bob@example.com\"}");
        long copy = create("/books/" + book + "/copies", "");

        checkout(copy, ada);
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].memberId").value(ada))
                .andExpect(jsonPath("$[0].returnedAt").doesNotExist());
        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        checkout(copy, bob);

        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].memberId").value(bob))
                .andExpect(jsonPath("$[0].returnedAt").doesNotExist())
                .andExpect(jsonPath("$[1].memberId").value(ada))
                .andExpect(jsonPath("$[1].returnedAt").exists())
                .andExpect(jsonPath("$[1].dueAt").exists());
        mvc.perform(get("/members/" + ada + "/loans")).andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].copyId").value(copy));

        mvc.perform(post("/copies/" + copy + "/return")).andExpect(status().isOk());
        mvc.perform(post("/copies/" + copy + "/retire")).andExpect(status().isOk());
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].returnedAt").exists());

        mvc.perform(delete("/members/" + ada)).andExpect(status().isNoContent());
        mvc.perform(get("/copies/" + copy + "/loans")).andExpect(jsonPath("$.length()").value(2));

        mvc.perform(get("/copies/99999/loans")).andExpect(status().isNotFound());
        mvc.perform(get("/members/99999/loans")).andExpect(status().isNotFound());
    }
}
