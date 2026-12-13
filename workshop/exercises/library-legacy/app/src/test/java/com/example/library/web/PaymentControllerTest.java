package com.example.library.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.exception.ErrorCode;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.facade.LibraryFacade;
import com.example.library.payment.PaymentExceedsBalanceException;
import com.example.library.payment.PaymentResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@WebMvcTest(LibraryController.class)
class PaymentControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    private ResultActions pay(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void recordingAPaymentReturns201() throws Exception {
        when(facade.recordPayment(eq(1L), any())).thenReturn(
                new PaymentResponse(4L, 1L, new BigDecimal("0.75"), Instant.parse("2026-12-03T08:51:55Z")));

        pay("/members/1/payments", "{\"amount\":0.75}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(4))
                .andExpect(jsonPath("$.memberId").value(1))
                .andExpect(jsonPath("$.amount").value(0.75))
                .andExpect(jsonPath("$.paidAt").value("2026-12-03T08:51:55Z"));
    }

    @Test
    void missingZeroNegativeOrOverPreciseAmountIsValidationError() throws Exception {
        String[] bodies = { "{}", "{\"amount\":null}", "{\"amount\":0}", "{\"amount\":0.00}", "{\"amount\":-1}",
                "{\"amount\":0.755}" };
        for (String body : bodies) {
            pay("/members/1/payments", body)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("amount"));
        }
        verify(facade, never()).recordPayment(any(), any());
    }

    @Test
    void validationMessageNamesTheRule() throws Exception {
        pay("/members/1/payments", "{\"amount\":0}")
                .andExpect(jsonPath("$.message").value("Field 'amount' must be greater than 0."));
        pay("/members/1/payments", "{\"amount\":0.755}")
                .andExpect(jsonPath("$.message").value("Field 'amount' must have at most 2 decimal places."));
        pay("/members/1/payments", "{}")
                .andExpect(jsonPath("$.message").value("Field 'amount' must not be null."));
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        mvc.perform(post("/members/1/payments")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void nonNumericMemberIdIsInvalidParameter() throws Exception {
        pay("/members/abc/payments", "{\"amount\":1}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void unknownMemberIsNotFound() throws Exception {
        when(facade.recordPayment(eq(9L), any())).thenThrow(new ResourceNotFoundException("Member", 9L));

        pay("/members/9/payments", "{\"amount\":1}").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND.name()));
    }

    @Test
    void overpaymentIsConflictOnAmount() throws Exception {
        when(facade.recordPayment(eq(1L), any()))
                .thenThrow(new PaymentExceedsBalanceException(1L, new BigDecimal("5.00"), new BigDecimal("1.00")));

        pay("/members/1/payments", "{\"amount\":5}").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_EXCEEDS_BALANCE"))
                .andExpect(jsonPath("$.field").value("amount"));
    }

    @Test
    void listingReturnsThePaymentsInTheOrderOfTheFacade() throws Exception {
        when(facade.listPayments(1L)).thenReturn(List.of(
                new PaymentResponse(5L, 1L, new BigDecimal("0.50"), Instant.parse("2026-12-04T08:00:00Z")),
                new PaymentResponse(4L, 1L, new BigDecimal("0.75"), Instant.parse("2026-12-03T08:51:55Z"))));

        mvc.perform(get("/members/1/payments")).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(5))
                .andExpect(jsonPath("$[0].amount").value(0.5))
                .andExpect(jsonPath("$[1].paidAt").value("2026-12-03T08:51:55Z"));
    }

    @Test
    void listingWithoutPaymentsIsAnEmptyArray() throws Exception {
        when(facade.listPayments(1L)).thenReturn(List.of());

        mvc.perform(get("/members/1/payments")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void listingForAnUnknownMemberIsNotFound() throws Exception {
        when(facade.listPayments(9L)).thenThrow(new ResourceNotFoundException("Member", 9L));

        mvc.perform(get("/members/9/payments")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void listingWithANonNumericMemberIdIsInvalidParameter() throws Exception {
        mvc.perform(get("/members/abc/payments")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }
}
