package com.example.library.web;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.dto.LoanResponse;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.facade.LibraryFacade;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class LoanHistoryControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void copyLoansAreReturnedAsJson() throws Exception {
        when(facade.listCopyLoans(5L)).thenReturn(List.of(new LoanResponse(1L, 5L, 2L,
                Instant.parse("2026-12-03T08:51:55Z"), Instant.parse("2026-12-17T08:51:55Z"), null)));

        mvc.perform(get("/copies/5/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].copyId").value(5))
                .andExpect(jsonPath("$[0].memberId").value(2))
                .andExpect(jsonPath("$[0].checkedOutAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$[0].dueAt").value("2026-12-17T08:51:55Z"))
                .andExpect(jsonPath("$[0].returnedAt").isEmpty());
    }

    @Test
    void lostLoanShowsFlagAndReplacementFee() throws Exception {
        when(facade.listCopyLoans(5L)).thenReturn(List.of(new LoanResponse(1L, 5L, 2L,
                Instant.parse("2026-12-03T08:51:55Z"), Instant.parse("2026-12-17T08:51:55Z"),
                Instant.parse("2026-12-05T08:51:55Z"), new BigDecimal("0.00"), true, new BigDecimal("15.00"))));

        mvc.perform(get("/copies/5/loans")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].lost").value(true))
                .andExpect(jsonPath("$[0].lateFee").value(0.0))
                .andExpect(jsonPath("$[0].replacementFee").value(15.0));
    }

    @Test
    void ordinaryLoanIsNotLost() throws Exception {
        when(facade.listCopyLoans(5L)).thenReturn(List.of(new LoanResponse(1L, 5L, 2L,
                Instant.parse("2026-12-03T08:51:55Z"), Instant.parse("2026-12-17T08:51:55Z"), null)));

        mvc.perform(get("/copies/5/loans")).andExpect(jsonPath("$[0].lost").value(false))
                .andExpect(jsonPath("$[0].replacementFee").isEmpty());
    }

    @Test
    void memberLoansUnknownMemberUsesErrorEnvelope() throws Exception {
        when(facade.listMemberLoans(8L)).thenThrow(new ResourceNotFoundException("Member", 8L));

        mvc.perform(get("/members/8/loans")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
