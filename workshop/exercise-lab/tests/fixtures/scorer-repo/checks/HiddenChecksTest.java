package com.example.scorerfixture;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class HiddenChecksTest {

    @Autowired
    MockMvc mvc;

    @Test
    void check_01_ping_still_answers() throws Exception {
        mvc.perform(get("/ping")).andExpect(status().isOk());
    }

    @Test
    void check_02_hello_greets() throws Exception {
        mvc.perform(get("/hello")).andExpect(content().string("hello"));
    }
}