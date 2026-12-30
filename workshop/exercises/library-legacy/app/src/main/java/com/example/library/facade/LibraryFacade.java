package com.example.library.facade;

import java.time.LocalDate;
import java.util.List;

import com.example.library.balance.MemberBalanceResolver;
import com.example.library.damaged.DamagedCopiesService;
import com.example.library.dto.BookRequest;
import com.example.library.dto.BookResponse;
import com.example.library.dto.CheckoutRequest;
import com.example.library.dto.CopyResponse;
import com.example.library.dto.MemberRequest;
import com.example.library.dto.LoanResponse;
import com.example.library.dto.MemberResponse;
import com.example.library.dto.OverdueCopyResponse;
import com.example.library.dto.ReturnRequest;
import com.example.library.lending.ReturnCommand;
import com.example.library.mapper.ReturnCommandMapping;
import com.example.library.reservation.ReservationRequest;
import com.example.library.reservation.ReservationResponse;
import com.example.library.history.LoanHistoryService;
import com.example.library.history.v2.LoanHistoryQuery;
import com.example.library.history.v2.LoanHistoryAssembler;
import com.example.library.history.v2.LoanHistoryReadFacade;
import com.example.library.hold.ExpiresHolds;
import com.example.library.domain.Member;
import com.example.library.lending.LendingService;
import com.example.library.lending.MemberBlockedResolver;
import com.example.library.mapper.BookMapper;
import com.example.library.mapper.CopyMapper;
import com.example.library.mapper.LoanMapper;
import com.example.library.mapper.MemberMapper;
import com.example.library.payment.PaymentMapper;
import com.example.library.payment.PaymentRequest;
import com.example.library.payment.PaymentResponse;
import com.example.library.payment.PaymentService;
import com.example.library.payment.RecordPaymentCommand;
import com.example.library.reservation.ReservationMapper;
import com.example.library.overdue.adapter.in.web.OverdueReportWebAdapter;
import com.example.library.reservation.ReservationService;
import com.example.library.reservation.ReserveCommand;
import com.example.library.pickup.HeldCopyResponse;
import com.example.library.pickup.adapter.in.web.HeldCopiesWebAdapter;
import com.example.library.popular.PopularBookResponse;
import com.example.library.popular.PopularBooksMapper;
import com.example.library.popular.PopularBooksService;
import com.example.library.search.BookSearchCriteria;
import com.example.library.service.BookService;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;
import com.example.library.summary.MemberSummaryMapper;
import com.example.library.summary.MemberSummaryResponse;
import com.example.library.summary.MemberSummaryService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Transactional
public class LibraryFacade {

    private final BookService bookService;
    private final MemberService memberService;
    private final CopyService copyService;
    private final LendingService lendingService;
    private final BookMapper bookMapper;
    private final MemberMapper memberMapper;
    private final CopyMapper copyMapper;
    private final OverdueReportWebAdapter overdueReportWebAdapter;
    private final LoanHistoryAssembler loanHistoryAssembler;
    private final MemberBlockedResolver memberBlockedResolver;
    private final ReservationService reservationService;
    private final ReservationMapper reservationMapper;
    private final MemberBalanceResolver memberBalanceResolver;
    private final PaymentService paymentService;
    private final PaymentMapper paymentMapper;
    private final MemberSummaryService memberSummaryService;
    private final MemberSummaryMapper memberSummaryMapper;
    private final PopularBooksService popularBooksService;
    private final PopularBooksMapper popularBooksMapper;
    private final HeldCopiesWebAdapter heldCopiesWebAdapter;
    private final ReturnCommandMapping returnMapper;
    private final DamagedCopiesService damagedCopiesService;

    public LibraryFacade(BookService bookService, MemberService memberService, CopyService copyService,
            LendingService lendingService, BookMapper bookMapper, MemberMapper memberMapper,
            CopyMapper copyMapper, OverdueReportWebAdapter overdueReportWebAdapter,
            LoanHistoryService loanHistoryService, LoanMapper loanMapper,
            MemberBlockedResolver memberBlockedResolver, ReservationService reservationService,
            ReservationMapper reservationMapper,
            MemberBalanceResolver memberBalanceResolver, PaymentService paymentService,
            PaymentMapper paymentMapper, MemberSummaryService memberSummaryService,
            MemberSummaryMapper memberSummaryMapper, PopularBooksService popularBooksService,
            PopularBooksMapper popularBooksMapper, HeldCopiesWebAdapter heldCopiesWebAdapter,
            ReturnCommandMapping returnMapper, DamagedCopiesService damagedCopiesService) {
        this(bookService, memberService, copyService, lendingService, bookMapper, memberMapper, copyMapper,
                overdueReportWebAdapter, new LoanHistoryAssembler(new LoanHistoryReadFacade(loanHistoryService, null, false), loanMapper,
                        null, false),
                memberBlockedResolver, reservationService, reservationMapper, memberBalanceResolver, paymentService,
                paymentMapper, memberSummaryService, memberSummaryMapper, popularBooksService, popularBooksMapper,
                heldCopiesWebAdapter, returnMapper, damagedCopiesService);
    }

    @Autowired
    public LibraryFacade(BookService bookService, MemberService memberService, CopyService copyService,
            LendingService lendingService, BookMapper bookMapper, MemberMapper memberMapper,
            CopyMapper copyMapper, OverdueReportWebAdapter overdueReportWebAdapter,
            LoanHistoryAssembler loanHistoryAssembler,
            MemberBlockedResolver memberBlockedResolver, ReservationService reservationService,
            ReservationMapper reservationMapper,
            MemberBalanceResolver memberBalanceResolver, PaymentService paymentService,
            PaymentMapper paymentMapper, MemberSummaryService memberSummaryService,
            MemberSummaryMapper memberSummaryMapper, PopularBooksService popularBooksService,
            PopularBooksMapper popularBooksMapper, HeldCopiesWebAdapter heldCopiesWebAdapter,
            ReturnCommandMapping returnMapper, DamagedCopiesService damagedCopiesService) {
        this.damagedCopiesService = damagedCopiesService;
        this.returnMapper = returnMapper;
        this.heldCopiesWebAdapter = heldCopiesWebAdapter;
        this.popularBooksService = popularBooksService;
        this.popularBooksMapper = popularBooksMapper;
        this.memberSummaryService = memberSummaryService;
        this.memberSummaryMapper = memberSummaryMapper;
        this.paymentService = paymentService;
        this.paymentMapper = paymentMapper;
        this.memberBalanceResolver = memberBalanceResolver;
        this.reservationService = reservationService;
        this.reservationMapper = reservationMapper;
        this.memberBlockedResolver = memberBlockedResolver;
        this.loanHistoryAssembler = loanHistoryAssembler;
        this.bookService = bookService;
        this.memberService = memberService;
        this.copyService = copyService;
        this.lendingService = lendingService;
        this.bookMapper = bookMapper;
        this.memberMapper = memberMapper;
        this.copyMapper = copyMapper;
        this.overdueReportWebAdapter = overdueReportWebAdapter;
    }

    public BookResponse createBook(BookRequest request) {
        return bookMapper.toResponse(bookService.create(bookMapper.toEntity(request)));
    }

    public BookResponse updateBook(Long bookId, BookRequest request) {
        return bookMapper.toResponse(bookService.update(bookId, bookMapper.toEntity(request)));
    }

    public void removeBook(Long bookId) {
        bookService.remove(bookId);
    }

    @Transactional(readOnly = true)
    public List<BookResponse> listBooks() {
        return bookService.findAll().stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<BookResponse> searchBooks(String search) {
        BookSearchCriteria criteria = BookSearchCriteria.of(search);
        if (criteria.isEmpty()) {
            return listBooks();
        }
        return bookService.search(criteria).stream().map(bookMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public List<PopularBookResponse> popularBooks(LocalDate start, LocalDate end) {
        return popularBooksService.report(popularBooksMapper.toQuery(start, end)).stream()
                .map(popularBooksMapper::toResponse).toList();
    }

    public CopyResponse addCopy(Long bookId) {
        return copyMapper.toResponse(copyService.addCopy(bookId));
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public List<CopyResponse> listCopies(Long bookId) {
        return listCopies(bookId, true);
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public List<CopyResponse> listCopies(Long bookId, boolean includeRetired) {
        return copyService.listForBook(bookId, includeRetired).stream().map(copyMapper::toResponse).toList();
    }

    public MemberResponse createMember(MemberRequest request) {
        return toMemberResponse(memberService.create(memberMapper.toEntity(request)));
    }

    public MemberResponse updateMember(Long memberId, MemberRequest request) {
        return toMemberResponse(memberService.update(memberId, memberMapper.toEntity(request)));
    }

    public void removeMember(Long memberId) {
        memberService.remove(memberId);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers() {
        return memberService.findAll().stream().map(this::toMemberResponse).toList();
    }

    @Transactional(readOnly = true)
    public MemberResponse getMember(Long memberId) {
        return toMemberResponse(memberService.getRequired(memberId));
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public MemberSummaryResponse getMemberSummary(Long memberId) {
        return memberSummaryMapper.toResponse(memberSummaryService.summarize(memberId));
    }

    private MemberResponse toMemberResponse(Member member) {
        return memberMapper.toResponse(member, memberBlockedResolver.isBlocked(member),
                memberBalanceResolver.balanceOf(member));
    }

    public PaymentResponse recordPayment(Long memberId, PaymentRequest request) {
        RecordPaymentCommand command = paymentMapper.toCommand(memberId, request);
        return paymentMapper.toResponse(paymentService.record(command.memberId(), command.amount()));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listPayments(Long memberId) {
        return paymentService.listForMember(memberId).stream().map(paymentMapper::toResponse).toList();
    }

    @ExpiresHolds
    public CopyResponse checkout(Long copyId, CheckoutRequest request) {
        return copyMapper.toResponse(lendingService.checkout(copyId, request.memberId(), request.loanDays()));
    }

    public CopyResponse giveBack(Long copyId) {
        return copyMapper.toResponse(lendingService.giveBack(copyId));
    }

    public CopyResponse giveBack(Long copyId, ReturnRequest request) {
        ReturnCommand command = returnMapper.toCommand(copyId, request);
        return copyMapper.toResponse(lendingService.giveBack(command.copyId(), command.condition()));
    }

    @Transactional(readOnly = true)
    public List<OverdueCopyResponse> listOverdue() {
        return overdueReportWebAdapter.handle();
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public List<HeldCopyResponse> listHeldCopies() {
        return heldCopiesWebAdapter.handle();
    }

    @Transactional(readOnly = true)
    public List<CopyResponse> listDamagedCopies() {
        return damagedCopiesService.findDamaged().stream().map(copyMapper::toResponse).toList();
    }

    @ExpiresHolds
    public CopyResponse retire(Long copyId) {
        return copyMapper.toResponse(lendingService.retire(copyId));
    }

    public CopyResponse reportLost(Long copyId) {
        return copyMapper.toResponse(lendingService.reportLost(copyId));
    }

    public CopyResponse renew(Long copyId) {
        return copyMapper.toResponse(lendingService.renew(copyId));
    }

    @Transactional(readOnly = true)
    public List<LoanResponse> listCopyLoans(Long copyId) {
        return loanHistoryAssembler.assemble(LoanHistoryQuery.forCopy(copyId));
    }

    @Transactional(readOnly = true)
    public List<LoanResponse> listMemberLoans(Long memberId) {
        return loanHistoryAssembler.assemble(LoanHistoryQuery.forMember(memberId));
    }

    @ExpiresHolds
    public ReservationResponse reserve(Long bookId, ReservationRequest request) {
        ReserveCommand command = reservationMapper.toCommand(bookId, request);
        return reservationMapper.toResponse(reservationService.reserve(command.bookId(), command.memberId(),
                command.editionBookId()));
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public List<ReservationResponse> listReservations(Long bookId) {
        return reservationService.listForBook(bookId).stream().map(reservationMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    @ExpiresHolds
    public ReservationResponse getReservation(Long bookId, Long memberId) {
        return reservationMapper.toResponse(reservationService.getForMember(bookId, memberId));
    }

    @ExpiresHolds
    public void cancelReservation(Long bookId, Long memberId) {
        reservationService.cancel(bookId, memberId);
    }}

