package com.example.library.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.InvalidFieldException;
import com.example.library.facade.LibraryFacade;
import com.example.library.popular.PopularBookResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class PopularBooksControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void returnsTheReportShapeAndPassesTheDates() throws Exception {
        when(facade.popularBooks(LocalDate.parse("2026-11-01"), LocalDate.parse("2026-11-30")))
                .thenReturn(List.of(new PopularBookResponse(1L, "Dune", "Frank Herbert", 7, 2)));

        mvc.perform(get("/books/popular?start=2026-11-01&end=2026-11-30")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].bookId").value(1)).andExpect(jsonPath("$[0].title").value("Dune"))
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"))
                .andExpect(jsonPath("$[0].loanCount").value(7))
                .andExpect(jsonPath("$[0].reservationsWaiting").value(2));
    }

    @Test
    void datesAreOptional() throws Exception {
        when(facade.popularBooks(null, null)).thenReturn(List.of());

        mvc.perform(get("/books/popular")).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());

        verify(facade).popularBooks(null, null);
    }

    @Test
    void anUnparseableDateIsAnInvalidParameter() throws Exception {
        mvc.perform(get("/books/popular?start=yesterday")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"))
                .andExpect(jsonPath("$.field").value("start"));
        mvc.perform(get("/books/popular?end=2026-13-01")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void startAfterEndIsAValidationFailure() throws Exception {
        when(facade.popularBooks(LocalDate.parse("2026-11-02"), LocalDate.parse("2026-11-01")))
                .thenThrow(new InvalidFieldException("start", "must not be after 'end'"));

        mvc.perform(get("/books/popular?start=2026-11-02&end=2026-11-01")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.VALIDATION_FAILED.name()))
                .andExpect(jsonPath("$.field").value("start"));
    }
}
