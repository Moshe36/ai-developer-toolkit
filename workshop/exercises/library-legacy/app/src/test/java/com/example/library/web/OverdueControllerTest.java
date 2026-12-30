package com.example.library.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.example.library.dto.OverdueCopyResponse;
import com.example.library.facade.LibraryFacade;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class OverdueControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void overdueListIsReturnedAsJson() throws Exception {
        when(facade.listOverdue()).thenReturn(List.of(new OverdueCopyResponse(1L, "Dune", 2L, 3L,
                "Ada Lovelace", Instant.parse("2026-11-20T08:51:55Z"), 13)));

        mvc.perform(get("/copies/overdue"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].bookId").value(1))
                .andExpect(jsonPath("$[0].bookTitle").value("Dune"))
                .andExpect(jsonPath("$[0].copyId").value(2))
                .andExpect(jsonPath("$[0].memberId").value(3))
                .andExpect(jsonPath("$[0].memberName").value("Ada Lovelace"))
                .andExpect(jsonPath("$[0].dueAt").value("2026-11-20T08:51:55Z"))
                .andExpect(jsonPath("$[0].daysOverdue").value(13));
    }

    @Test
    void emptyOverdueListIsEmptyArray() throws Exception {
        when(facade.listOverdue()).thenReturn(List.of());

        mvc.perform(get("/copies/overdue")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
}
