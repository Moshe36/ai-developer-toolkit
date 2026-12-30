package com.example.library.web;

import java.time.LocalDate;
import java.util.List;

import com.example.library.constants.BookConstants;
import com.example.library.constants.CopyConstants;
import com.example.library.constants.LoanConstants;
import com.example.library.constants.LostCopyConstants;
import com.example.library.constants.OverdueConstants;
import com.example.library.payment.PaymentConstants;
import com.example.library.payment.PaymentRequest;
import com.example.library.payment.PaymentResponse;
import com.example.library.reservation.ReservationConstants;
import com.example.library.damaged.DamagedCopiesConstants;
import com.example.library.dto.BookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.CheckoutRequest;
import com.example.library.dto.CopyResponse;
import com.example.library.dto.LoanResponse;
import com.example.library.dto.MemberRequest;
import com.example.library.dto.MemberResponse;
import com.example.library.dto.OverdueCopyResponse;
import com.example.library.dto.ReturnRequest;
import com.example.library.reservation.ReservationRequest;
import com.example.library.reservation.ReservationResponse;
import com.example.library.facade.LibraryFacade;
import com.example.library.pickup.HeldCopyResponse;
import com.example.library.pickup.PickupConstants;
import com.example.library.popular.PopularBookResponse;
import com.example.library.popular.PopularBooksConstants;
import com.example.library.summary.MemberSummaryConstants;
import com.example.library.summary.MemberSummaryResponse;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LibraryController {

    private final LibraryFacade facade;

    public LibraryController(LibraryFacade facade) {
        this.facade = facade;
    }

    @PostMapping(path = "/books", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        return facade.createBook(request);
    }

    @PutMapping(path = "/books/{bookId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public BookResponse updateBook(@PathVariable Long bookId, @Valid @RequestBody BookRequest request) {
        return facade.updateBook(bookId, request);
    }

    @DeleteMapping(path = "/books/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeBook(@PathVariable Long bookId) {
        facade.removeBook(bookId);
    }

    @GetMapping(path = "/books", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<BookResponse> listBooks(
            @RequestParam(name = BookConstants.SEARCH_PARAM, required = false) String search) {
        return facade.searchBooks(search);
    }

    @GetMapping(path = PopularBooksConstants.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<PopularBookResponse> popularBooks(
            @RequestParam(name = PopularBooksConstants.PARAM_START, required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam(name = PopularBooksConstants.PARAM_END, required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return facade.popularBooks(start, end);
    }

    @PostMapping(path = "/books/{bookId}/copies", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public CopyResponse addCopy(@PathVariable Long bookId) {
        return facade.addCopy(bookId);
    }

    @GetMapping(path = "/books/{bookId}/copies", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<CopyResponse> listCopies(@PathVariable Long bookId,
            @RequestParam(name = CopyConstants.INCLUDE_RETIRED_PARAM,
                    defaultValue = CopyConstants.INCLUDE_RETIRED_DEFAULT) boolean includeRetired) {
        return facade.listCopies(bookId, includeRetired);
    }

    @PostMapping(path = "/members", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse createMember(@Valid @RequestBody MemberRequest request) {
        return facade.createMember(request);
    }

    @GetMapping(path = "/members/{memberId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MemberResponse getMember(@PathVariable Long memberId) {
        return facade.getMember(memberId);
    }

    @PutMapping(path = "/members/{memberId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public MemberResponse updateMember(@PathVariable Long memberId, @Valid @RequestBody MemberRequest request) {
        return facade.updateMember(memberId, request);
    }

    @DeleteMapping(path = "/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeMember(@PathVariable Long memberId) {
        facade.removeMember(memberId);
    }

    @GetMapping(path = MemberSummaryConstants.MEMBER_SUMMARY_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public MemberSummaryResponse getMemberSummary(@PathVariable Long memberId) {
        return facade.getMemberSummary(memberId);
    }

    @PostMapping(path = PaymentConstants.MEMBER_PAYMENTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse recordPayment(@PathVariable Long memberId, @Valid @RequestBody PaymentRequest request) {
        return facade.recordPayment(memberId, request);
    }

    @GetMapping(path = PaymentConstants.MEMBER_PAYMENTS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<PaymentResponse> listPayments(@PathVariable Long memberId) {
        return facade.listPayments(memberId);
    }

    @GetMapping(path = "/members", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<MemberResponse> listMembers() {
        return facade.listMembers();
    }

    @GetMapping(path = OverdueConstants.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<OverdueCopyResponse> listOverdue() {
        return facade.listOverdue();
    }

    @GetMapping(path = PickupConstants.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<HeldCopyResponse> listHeldCopies() {
        return facade.listHeldCopies();
    }

    @GetMapping(path = DamagedCopiesConstants.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<CopyResponse> listDamagedCopies() {
        return facade.listDamagedCopies();
    }

    @PostMapping(path = "/copies/{copyId}/checkout", produces = MediaType.APPLICATION_JSON_VALUE)
    public CopyResponse checkout(@PathVariable Long copyId, @Valid @RequestBody CheckoutRequest request) {
        return facade.checkout(copyId, request);
    }

    @PostMapping(path = "/copies/{copyId}/return", produces = MediaType.APPLICATION_JSON_VALUE)
    public CopyResponse giveBack(@PathVariable Long copyId,
            @Valid @RequestBody(required = false) ReturnRequest request) {
        return facade.giveBack(copyId, request);
    }

    @PostMapping(path = "/copies/{copyId}/retire", produces = MediaType.APPLICATION_JSON_VALUE)
    public CopyResponse retire(@PathVariable Long copyId) {
        return facade.retire(copyId);
    }

    @PostMapping(path = "/copies/{copyId}/renew", produces = MediaType.APPLICATION_JSON_VALUE)
    public CopyResponse renew(@PathVariable Long copyId) {
        return facade.renew(copyId);
    }

    @PostMapping(path = LostCopyConstants.PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public CopyResponse reportLost(@PathVariable Long copyId) {
        return facade.reportLost(copyId);
    }

    @GetMapping(path = LoanConstants.COPY_LOANS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<LoanResponse> listCopyLoans(@PathVariable Long copyId) {
        return facade.listCopyLoans(copyId);
    }

    @GetMapping(path = LoanConstants.MEMBER_LOANS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<LoanResponse> listMemberLoans(@PathVariable Long memberId) {
        return facade.listMemberLoans(memberId);
    }

    @PostMapping(path = ReservationConstants.BOOK_RESERVATIONS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@PathVariable Long bookId, @Valid @RequestBody ReservationRequest request) {
        return facade.reserve(bookId, request);
    }

    @GetMapping(path = ReservationConstants.BOOK_RESERVATIONS_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public List<ReservationResponse> listReservations(@PathVariable Long bookId) {
        return facade.listReservations(bookId);
    }

    @GetMapping(path = ReservationConstants.MEMBER_RESERVATION_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
    public ReservationResponse getReservation(@PathVariable Long bookId, @PathVariable Long memberId) {
        return facade.getReservation(bookId, memberId);
    }

    @DeleteMapping(path = ReservationConstants.MEMBER_RESERVATION_PATH)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelReservation(@PathVariable Long bookId, @PathVariable Long memberId) {
        facade.cancelReservation(bookId, memberId);
    }}
