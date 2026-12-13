package com.example.library.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.example.library.domain.CopyStatus;
import com.example.library.dto.BookResponse;
import com.example.library.dto.CheckoutRequest;
import com.example.library.dto.CopyResponse;
import com.example.library.dto.MemberResponse;
import com.example.library.exception.ErrorCode;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.exception.StateConflictException;
import com.example.library.facade.LibraryFacade;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LibraryController.class)
class LibraryControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    LibraryFacade facade;

    @Test
    void createBookReturns201() throws Exception {
        when(facade.createBook(any())).thenReturn(new BookResponse(1L, "Dune", "Frank Herbert", null, null));

        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Dune"))
                .andExpect(jsonPath("$.author").value("Frank Herbert"))
                .andExpect(jsonPath("$.isbn").isEmpty())
                .andExpect(jsonPath("$.publicationYear").isEmpty());
    }

    @Test
    void createBookWithIsbnAndYearReturns201() throws Exception {
        when(facade.createBook(any()))
                .thenReturn(new BookResponse(1L, "Dune", "Frank Herbert", "9780306406157", 1965));

        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"978-0-306-40615-7\",\"publicationYear\":1965}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.isbn").value("9780306406157"))
                .andExpect(jsonPath("$.publicationYear").value(1965));
    }

    @Test
    void invalidIsbnIsValidationError() throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"978-0-306-40615-8\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Field 'isbn' must be a valid ISBN-10 or ISBN-13."))
                .andExpect(jsonPath("$.field").value("isbn"));
    }

    @Test
    void invalidPublicationYearIsValidationError() throws Exception {
        for (String year : new String[] { "999", "10000", "-5", "2999" }) {
            mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"publicationYear\":" + year + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("publicationYear"));
        }
    }

    @Test
    void duplicateIsbnIsConflict() throws Exception {
        when(facade.createBook(any())).thenThrow(
                new StateConflictException(ErrorCode.ISBN_ALREADY_USED, "A book with this ISBN already exists.", "isbn"));

        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"9780306406157\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("isbn"));
    }

    @Test
    void blankTitleIsValidationError() throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\" \",\"author\":\"Frank Herbert\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Field 'title' must not be blank."))
                .andExpect(jsonPath("$.field").value("title"));
    }

    @Test
    void invalidEmailIsValidationError() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"nope\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void unknownMemberTypeIsValidationErrorOnCreateAndEdit() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\",\"type\":\"VIP\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.message").value("Field 'type' must be one of STANDARD, SENIOR, STAFF."))
                .andExpect(jsonPath("$.field").value("type"));
        mvc.perform(put("/members/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\",\"type\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("type"));
    }

    @Test
    void missingEmailIsValidationError() throws Exception {
        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Ada\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void malformedJsonIsMalformedRequest() throws Exception {
        mvc.perform(post("/books").contentType(MediaType.APPLICATION_JSON).content("{oops"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.field").doesNotExist());
    }

    @Test
    void missingBodyIsMalformedRequest() throws Exception {
        mvc.perform(post("/copies/1/checkout").contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void missingMemberIdIsValidationError() throws Exception {
        mvc.perform(post("/copies/1/checkout").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("memberId"));
    }

    @Test
    void nonNumericIdIsInvalidParameter() throws Exception {
        mvc.perform(get("/books/abc/copies"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void unknownBookIsNotFound() throws Exception {
        when(facade.listCopies(42L, true)).thenThrow(new ResourceNotFoundException("Book", 42L));

        mvc.perform(get("/books/42/copies"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("Book with id 42 was not found."))
                .andExpect(jsonPath("$.field").isEmpty());
    }

    @Test
    void duplicateEmailIsConflict() throws Exception {
        when(facade.createMember(any())).thenThrow(
                new StateConflictException(ErrorCode.EMAIL_ALREADY_USED, "A member with this email address already exists.", "email"));

        mvc.perform(post("/members").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EMAIL_ALREADY_USED"))
                .andExpect(jsonPath("$.field").value("email"));
    }

    @Test
    void checkoutReturnsCopy() throws Exception {
        when(facade.checkout(eq(1L), any())).thenReturn(
                new CopyResponse(1L, 1L, CopyStatus.CHECKED_OUT, 2L, Instant.parse("2026-12-03T08:51:55Z"),
                        Instant.parse("2026-12-17T08:51:55Z"), 0));

        mvc.perform(post("/copies/1/checkout").contentType(MediaType.APPLICATION_JSON).content("{\"memberId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.memberId").value(2))
                .andExpect(jsonPath("$.checkedOutAt").value("2026-12-03T08:51:55Z"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-17T08:51:55Z"));
    }

    @Test
    void checkoutPassesLoanDaysToFacade() throws Exception {
        when(facade.checkout(eq(1L), any())).thenReturn(
                new CopyResponse(1L, 1L, CopyStatus.CHECKED_OUT, 2L, Instant.parse("2026-12-03T08:51:55Z"),
                        Instant.parse("2026-12-10T08:51:55Z"), 0));

        mvc.perform(post("/copies/1/checkout").contentType(MediaType.APPLICATION_JSON)
                .content("{\"memberId\":2,\"loanDays\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueAt").value("2026-12-10T08:51:55Z"));
        verify(facade).checkout(1L, new CheckoutRequest(2L, 7L));
    }

    @Test
    void checkoutRejectsLoanDaysOutsideRange() throws Exception {
        for (String days : new String[] { "0", "29", "-3", "99999999999" }) {
            mvc.perform(post("/copies/1/checkout").contentType(MediaType.APPLICATION_JSON)
                    .content("{\"memberId\":2,\"loanDays\":" + days + "}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.field").value("loanDays"))
                    .andExpect(jsonPath("$.message").value("Field 'loanDays' must be between 1 and 28 days."));
        }
    }

    @Test
    void renewReturnsCopyWithRenewals() throws Exception {
        when(facade.renew(1L)).thenReturn(
                new CopyResponse(1L, 1L, CopyStatus.CHECKED_OUT, 2L, Instant.parse("2026-12-03T08:51:55Z"),
                        Instant.parse("2026-12-31T08:51:55Z"), 1));

        mvc.perform(post("/copies/1/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CHECKED_OUT"))
                .andExpect(jsonPath("$.dueAt").value("2026-12-31T08:51:55Z"))
                .andExpect(jsonPath("$.renewals").value(1));
    }

    @Test
    void returnedCopyHasNullMemberAndTime() throws Exception {
        when(facade.giveBack(org.mockito.ArgumentMatchers.eq(1L), org.mockito.ArgumentMatchers.any())).thenReturn(new CopyResponse(1L, 1L, CopyStatus.AVAILABLE, null, null, null, 0));

        mvc.perform(post("/copies/1/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AVAILABLE"))
                .andExpect(jsonPath("$.memberId").isEmpty())
                .andExpect(jsonPath("$.checkedOutAt").isEmpty())
                .andExpect(jsonPath("$.dueAt").isEmpty());
    }

    @Test
    void listsAreReturnedAsArrays() throws Exception {
        when(facade.searchBooks(null)).thenReturn(List.of(new BookResponse(1L, "Dune", "Frank Herbert", null, null)));
        when(facade.listMembers()).thenReturn(List.of(new MemberResponse(1L, "Ada", "ada@example.com", false, new BigDecimal("0.00"), "STANDARD", null)));

        mvc.perform(get("/books")).andExpect(status().isOk()).andExpect(jsonPath("$[0].title").value("Dune"));
        mvc.perform(get("/members")).andExpect(status().isOk()).andExpect(jsonPath("$[0].email").value("ada@example.com"));
    }

    @Test
    void searchParameterIsPassedToFacade() throws Exception {
        when(facade.searchBooks("herb")).thenReturn(List.of(new BookResponse(1L, "Dune", "Frank Herbert", null, null)));
        when(facade.searchBooks("zzz")).thenReturn(List.of());

        mvc.perform(get("/books").param("search", "herb")).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].author").value("Frank Herbert"));
        mvc.perform(get("/books").param("search", "zzz")).andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void updateBookReturnsUpdatedBook() throws Exception {
        when(facade.updateBook(eq(1L), any()))
                .thenReturn(new BookResponse(1L, "Dune", "Frank Herbert", "9780306406157", 1965));

        mvc.perform(put("/books/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"Dune\",\"author\":\"Frank Herbert\",\"isbn\":\"978-0-306-40615-7\",\"publicationYear\":1965}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.isbn").value("9780306406157"));
    }

    @Test
    void updateBookValidatesAndMapsConflicts() throws Exception {
        mvc.perform(put("/books/1").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"\",\"author\":\"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.field").value("title"));
        mvc.perform(put("/books/abc").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T\",\"author\":\"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
        when(facade.updateBook(eq(2L), any())).thenThrow(new StateConflictException(ErrorCode.ISBN_ALREADY_USED,
                "A book with this ISBN already exists.", "isbn"));
        mvc.perform(put("/books/2").contentType(MediaType.APPLICATION_JSON).content("{\"title\":\"T\",\"author\":\"A\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ISBN_ALREADY_USED"));
    }

    @Test
    void removeBookReturns204Or409Or404() throws Exception {
        mvc.perform(delete("/books/1")).andExpect(status().isNoContent());
        doThrow(new StateConflictException(ErrorCode.BOOK_HAS_COPIES, "still has copies", null))
                .when(facade).removeBook(2L);
        mvc.perform(delete("/books/2")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOK_HAS_COPIES"))
                .andExpect(jsonPath("$.field").isEmpty());
        doThrow(new ResourceNotFoundException("Book", 3L)).when(facade).removeBook(3L);
        mvc.perform(delete("/books/3")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void updateMemberReturnsUpdatedMember() throws Exception {
        when(facade.updateMember(eq(1L), any())).thenReturn(new MemberResponse(1L, "Ada", "ada@example.com", false, new BigDecimal("0.00"), "STANDARD", null));

        mvc.perform(put("/members/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"ada@example.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"));
        mvc.perform(put("/members/1").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Ada\",\"email\":\"nope\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.field").value("email"));
        mvc.perform(put("/members/1")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void removeMemberReturns204Or409() throws Exception {
        mvc.perform(delete("/members/1")).andExpect(status().isNoContent());
        doThrow(new StateConflictException(ErrorCode.MEMBER_HAS_CHECKED_OUT_COPIES, "has copies out", null))
                .when(facade).removeMember(2L);
        mvc.perform(delete("/members/2")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEMBER_HAS_CHECKED_OUT_COPIES"));
    }

    @Test
    void unknownRouteUsesEnvelope() throws Exception {
        mvc.perform(get("/nothing-here"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void memberDetailsShowTheBlockedFlag() throws Exception {
        when(facade.getMember(1L)).thenReturn(new MemberResponse(1L, "Ada", "ada@example.com", true, new BigDecimal("12.50"), "STANDARD", null));

        mvc.perform(get("/members/1")).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.blocked").value(true)).andExpect(jsonPath("$.balance").value(12.5));
        mvc.perform(get("/members/abc")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PARAMETER"));
    }

    @Test
    void memberSummaryReturnsTheSummaryShape() throws Exception {
        when(facade.getMemberSummary(3L)).thenReturn(new com.example.library.summary.MemberSummaryResponse(3L, 2, 1,
                1, new BigDecimal("0.75"), 3));

        mvc.perform(get("/members/3/summary")).andExpect(status().isOk())
                .andExpect(jsonPath("$.memberId").value(3))
                .andExpect(jsonPath("$.copiesOnLoan").value(2))
                .andExpect(jsonPath("$.overdueCopies").value(1))
                .andExpect(jsonPath("$.reservationsWaiting").value(1))
                .andExpect(jsonPath("$.balance").value(0.75))
                .andExpect(jsonPath("$.loansRemaining").value(3));
    }

    @Test
    void memberSummaryForUnknownMemberIs404() throws Exception {
        when(facade.getMemberSummary(9L)).thenThrow(new ResourceNotFoundException("Member", 9L));

        mvc.perform(get("/members/9/summary")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }}

