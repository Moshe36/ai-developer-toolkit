package com.example.library;

import java.time.Clock;
import java.time.Instant;
import java.time.Year;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@RestController
@Transactional
public class LibraryController {

    public record BookRequest(@NotBlank String title, @NotBlank String author, String isbn, Integer publicationYear) {
    }

    public record BookResponse(Long id, String title, String author, String isbn, Integer publicationYear) {
        static BookResponse of(Book book) {
            return new BookResponse(book.getId(), book.getTitle(), book.getAuthor(), book.getIsbn(),
                    book.getPublicationYear());
        }
    }

    public record MemberRequest(@NotBlank String name, @NotBlank @Email String email, String type,
            Instant expiresAt) {
    }

    public record MemberResponse(Long id, String name, String email, boolean blocked,
            java.math.BigDecimal balance, MemberType type, Instant expiresAt) {
        static MemberResponse of(Member member, boolean blocked, java.math.BigDecimal balance) {
            return new MemberResponse(member.getId(), member.getName(), member.getEmail(), blocked, balance,
                    member.getType(), member.getExpiresAt());
        }
    }

    private boolean isExpired(Member member) {
        return !member.getExpiresAt().isAfter(clock.instant());
    }

    private void requireActive(Member member) {
        if (isExpired(member)) {
            throw ApiException.conflict("MEMBERSHIP_EXPIRED",
                    "Membership of member " + member.getId() + " has expired.", "memberId");
        }
    }

    private void validateExpiry(Instant expiresAt) {
        if (expiresAt != null && !expiresAt.isAfter(clock.instant())) {
            throw ApiException.invalid("Field 'expiresAt' must be in the future.", "expiresAt");
        }
    }

    private static MemberType parseMemberType(String raw) {
        if (raw == null) {
            return MemberType.STANDARD;
        }
        try {
            return MemberType.valueOf(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("Field 'type' must be one of STANDARD, SENIOR, STAFF.", "type");
        }
    }

    private MemberResponse toResponse(Member member) {
        java.math.BigDecimal balance = balanceOf(member.getId());
        return MemberResponse.of(member, isExpired(member) || hasOverdue(member.getId()) || isOverFeeLimit(balance),
                balance);
    }

    private static boolean isOverFeeLimit(java.math.BigDecimal balance) {
        return balance.compareTo(FEE_BLOCK_LIMIT) >= 0;
    }

    // Recorded late fees and replacement fees minus payments received.
    private java.math.BigDecimal balanceOf(Long memberId) {
        java.math.BigDecimal fees = loans.findByMemberIdOrderByCheckedOutAtDescIdDesc(memberId).stream()
                .map(l -> l.getLateFee() == null ? null
                        : l.getReplacementFee() == null ? l.getLateFee() : l.getLateFee().add(l.getReplacementFee()))
                .filter(java.util.Objects::nonNull)
                .reduce(java.math.BigDecimal.ZERO.setScale(2), java.math.BigDecimal::add);
        java.math.BigDecimal paid = payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId).stream()
                .map(Payment::getAmount)
                .reduce(java.math.BigDecimal.ZERO.setScale(2), java.math.BigDecimal::add);
        return fees.subtract(paid);
    }

    public record PaymentRequest(
            @NotNull @DecimalMin(value = "0", inclusive = false, message = "must be greater than 0") @Digits(integer = 9, fraction = 2, message = "must have at most 2 decimal places") java.math.BigDecimal amount) {
    }

    public record PaymentResponse(Long id, Long memberId, java.math.BigDecimal amount, Instant paidAt) {
        static PaymentResponse of(Payment p) {
            return new PaymentResponse(p.getId(), p.getMemberId(), p.getAmount(), p.getPaidAt());
        }
    }

    @PostMapping("/members/{memberId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse recordPayment(@PathVariable Long memberId, @Valid @RequestBody PaymentRequest request) {
        findMember(memberId);
        java.math.BigDecimal amount = request.amount().setScale(2);
        if (amount.compareTo(balanceOf(memberId)) > 0) {
            throw ApiException.conflict("PAYMENT_EXCEEDS_BALANCE",
                    "Payment of " + amount + " is larger than the balance of member " + memberId + ".", "amount");
        }
        return PaymentResponse.of(payments.save(new Payment(memberId, amount, clock.instant())));
    }

    public record MemberSummary(Long memberId, long copiesOnLoan, long overdueCopies, long reservationsWaiting,
            java.math.BigDecimal balance, long loansRemaining) {
    }

    @GetMapping("/members/{memberId}/summary")
    public MemberSummary memberSummary(@PathVariable Long memberId) {
        Member member = findMember(memberId);
        reservations.findByMemberId(memberId).stream().map(Reservation::getBookId).distinct()
                .forEach(this::expireHolds);
        long onLoan = copies.countByBorrowerIdAndStatus(memberId, CopyStatus.CHECKED_OUT);
        long overdueCount = copies.countByBorrowerIdAndStatusAndDueAtBefore(memberId, CopyStatus.CHECKED_OUT,
                clock.instant());
        long waiting = reservations.findByMemberId(memberId).size();
        return new MemberSummary(memberId, onLoan, overdueCount, waiting, balanceOf(memberId),
                Math.max(0, member.getType().getLoanLimit() - onLoan));
    }

    @GetMapping("/members/{memberId}/payments")
    public List<PaymentResponse> memberPayments(@PathVariable Long memberId) {
        findMember(memberId);
        return payments.findByMemberIdOrderByPaidAtDescIdDesc(memberId).stream().map(PaymentResponse::of).toList();
    }

    private boolean hasOverdue(Long memberId) {
        return copies.existsByBorrowerIdAndStatusAndDueAtBefore(memberId, CopyStatus.CHECKED_OUT, clock.instant());
    }

    static final int DEFAULT_LOAN_DAYS = 14;
    static final int MIN_LOAN_DAYS = 1;
    static final int MAX_LOAN_DAYS = 28;
    static final java.math.BigDecimal FEE_BLOCK_LIMIT = new java.math.BigDecimal("5.00");
    static final java.math.BigDecimal REPLACEMENT_FEE = new java.math.BigDecimal("15.00");
    static final int RENEWAL_DAYS = 14;
    static final int MAX_RENEWALS = 2;
    static final int HOLD_DAYS = 3;
    static final int POPULAR_DEFAULT_DAYS = 30;

    public record CheckoutRequest(@NotNull Long memberId,
            @Min(value = MIN_LOAN_DAYS, message = "must be between 1 and 28") @Max(value = MAX_LOAN_DAYS, message = "must be between 1 and 28") Integer loanDays) {
    }

    public record CopyResponse(Long id, Long bookId, CopyStatus status, Long memberId, Instant checkedOutAt,
            Instant dueAt, int renewals, Long heldForMemberId, Instant holdExpiresAt, CopyCondition condition) {
        static CopyResponse of(Copy copy) {
            Member borrower = copy.getBorrower();
            Member heldFor = copy.getHeldFor();
            return new CopyResponse(copy.getId(), copy.getBook().getId(), copy.getStatus(),
                    borrower == null ? null : borrower.getId(), copy.getCheckedOutAt(), copy.getDueAt(),
                    copy.getRenewals(), heldFor == null ? null : heldFor.getId(), copy.getHoldExpiresAt(),
                    copy.getCondition());
        }
    }

    public record OverdueEntry(Long bookId, String bookTitle, Long copyId, Long memberId, String memberName,
            Instant dueAt, long daysOverdue) {
    }

    public record HeldEntry(Long bookId, String bookTitle, Long copyId, Long memberId, String memberName,
            Instant holdExpiresAt) {
    }

    public record LoanResponse(Long id, Long copyId, Long memberId, Instant checkedOutAt, Instant dueAt,
            Instant returnedAt, java.math.BigDecimal lateFee, boolean lost, java.math.BigDecimal replacementFee,
            CopyCondition condition) {
        static LoanResponse of(Loan loan) {
            return new LoanResponse(loan.getId(), loan.getCopy().getId(), loan.getMemberId(),
                    loan.getCheckedOutAt(), loan.getDueAt(), loan.getReturnedAt(),
                    loan.getLateFee(), loan.isLost(), loan.getReplacementFee(), loan.getReturnCondition());
        }
    }

    public record ReturnRequest(String condition) {
    }

    public record ReservationRequest(@NotNull Long memberId, Long editionBookId) {
    }

    public record ReservationResponse(Long id, Long bookId, Long memberId, Instant createdAt, long position,
            boolean otherEditionAvailable) {
    }

    public record ErrorResponse(String code, String message, String field) {
    }

    private final BookRepository books;
    private final CopyRepository copies;
    private final MemberRepository members;
    private final LoanRepository loans;
    private final ReservationRepository reservations;
    private final PaymentRepository payments;
    private final Clock clock;

    public LibraryController(BookRepository books, CopyRepository copies, MemberRepository members,
            LoanRepository loans, ReservationRepository reservations, PaymentRepository payments, Clock clock) {
        this.payments = payments;
        this.reservations = reservations;
        this.books = books;
        this.copies = copies;
        this.members = members;
        this.loans = loans;
        this.clock = clock;
    }

    @PostMapping("/books")
    @ResponseStatus(HttpStatus.CREATED)
    public BookResponse createBook(@Valid @RequestBody BookRequest request) {
        String isbn = normalizeIsbn(request.isbn());
        validateYear(request.publicationYear());
        if (isbn != null && books.existsByIsbn(isbn)) {
            throw ApiException.conflict("ISBN_ALREADY_USED", "A book with this ISBN already exists.", "isbn");
        }
        return BookResponse.of(books.save(
                new Book(request.title().trim(), request.author().trim(), isbn, request.publicationYear())));
    }

    @PutMapping("/books/{bookId}")
    public BookResponse updateBook(@PathVariable Long bookId, @Valid @RequestBody BookRequest request) {
        Book book = findBook(bookId);
        String isbn = normalizeIsbn(request.isbn());
        validateYear(request.publicationYear());
        if (isbn != null && books.existsByIsbnAndIdNot(isbn, bookId)) {
            throw ApiException.conflict("ISBN_ALREADY_USED", "A book with this ISBN already exists.", "isbn");
        }
        book.update(request.title().trim(), request.author().trim(), isbn, request.publicationYear());
        books.flush();
        return BookResponse.of(book);
    }

    @DeleteMapping("/books/{bookId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBook(@PathVariable Long bookId) {
        Book book = findBook(bookId);
        if (copies.existsByBookId(bookId)) {
            throw ApiException.conflict("BOOK_HAS_COPIES", "Book " + bookId + " still has copies.", null);
        }
        reservations.deleteByBookId(bookId);
        books.delete(book);
    }

    private static String normalizeIsbn(String raw) {
        if (raw == null) {
            return null;
        }
        String isbn = raw.replaceAll("[-\\s]", "").toUpperCase();
        boolean valid = switch (isbn.length()) {
            case 10 -> isbn.matches("\\d{9}[\\dX]") && isbnSum(isbn, 10) % 11 == 0;
            case 13 -> isbn.matches("\\d{13}") && isbnSum(isbn, 13) % 10 == 0;
            default -> false;
        };
        if (!valid) {
            throw ApiException.invalid("Field 'isbn' must be a valid 10- or 13-digit ISBN.", "isbn");
        }
        return isbn;
    }

    private static int isbnSum(String isbn, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            char c = isbn.charAt(i);
            int digit = c == 'X' ? 10 : c - '0';
            sum += length == 10 ? digit * (10 - i) : digit * (i % 2 == 0 ? 1 : 3);
        }
        return sum;
    }

    private void validateYear(Integer year) {
        if (year != null && (year < 1000 || year > 9999 || year > Year.now(clock).getValue())) {
            throw ApiException.invalid(
                    "Field 'publicationYear' must be a four-digit year that is not in the future.", "publicationYear");
        }
    }

    @GetMapping("/books")
    public List<BookResponse> listBooks(@org.springframework.web.bind.annotation.RequestParam(required = false) String search) {
        String term = search == null ? "" : search.trim().toLowerCase(java.util.Locale.ROOT);
        return books.findAll().stream()
                .filter(b -> term.isEmpty()
                        || b.getTitle().toLowerCase(java.util.Locale.ROOT).contains(term)
                        || b.getAuthor().toLowerCase(java.util.Locale.ROOT).contains(term))
                .map(BookResponse::of).toList();
    }

    public record PopularBookEntry(Long bookId, String title, String author, long loanCount,
            long reservationsWaiting) {
    }

    @GetMapping("/books/popular")
    public List<PopularBookEntry> popularBooks(
            @org.springframework.web.bind.annotation.RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate start,
            @org.springframework.web.bind.annotation.RequestParam(required = false) @org.springframework.format.annotation.DateTimeFormat(iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate end) {
        java.time.LocalDate endDate = end != null ? end : java.time.LocalDate.now(clock);
        java.time.LocalDate startDate = start != null ? start : endDate.minusDays(POPULAR_DEFAULT_DAYS);
        if (startDate.isAfter(endDate)) {
            throw ApiException.invalid("Field 'start' must not be after 'end'.", "start");
        }
        Instant from = startDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        Instant to = endDate.plusDays(1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant();
        java.util.Map<Book, Long> counts = loans
                .findByCheckedOutAtGreaterThanEqualAndCheckedOutAtLessThan(from, to).stream()
                .collect(java.util.stream.Collectors.groupingBy(l -> l.getCopy().getBook(),
                        java.util.stream.Collectors.counting()));
        counts.keySet().forEach(b -> expireHolds(b.getId()));
        return counts.entrySet().stream()
                .map(e -> new PopularBookEntry(e.getKey().getId(), e.getKey().getTitle(), e.getKey().getAuthor(),
                        e.getValue(), reservations.countByBookId(e.getKey().getId())))
                .sorted(java.util.Comparator.comparingLong(PopularBookEntry::loanCount).reversed()
                        .thenComparing(PopularBookEntry::title).thenComparing(PopularBookEntry::bookId))
                .toList();
    }

    @PostMapping("/books/{bookId}/copies")
    @ResponseStatus(HttpStatus.CREATED)
    public CopyResponse addCopy(@PathVariable Long bookId) {
        return CopyResponse.of(copies.save(new Copy(findBook(bookId))));
    }

    @GetMapping("/books/{bookId}/copies")
    public List<CopyResponse> listCopies(@PathVariable Long bookId,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "true") boolean includeRetired) {
        findBook(bookId);
        return copies.findByBookIdOrderById(bookId).stream()
                .filter(c -> includeRetired || !c.isRetired())
                .map(CopyResponse::of).toList();
    }

    @PostMapping("/members")
    @ResponseStatus(HttpStatus.CREATED)
    public MemberResponse createMember(@Valid @RequestBody MemberRequest request) {
        MemberType type = parseMemberType(request.type());
        validateExpiry(request.expiresAt());
        rejectDuplicateEmail(request.email());
        Instant expiresAt = request.expiresAt() != null ? request.expiresAt()
                : clock.instant().atZone(java.time.ZoneOffset.UTC).plusYears(1).toInstant();
        return toResponse(members.save(new Member(request.name().trim(), request.email().trim(), type, expiresAt)));
    }

    @PutMapping("/members/{memberId}")
    public MemberResponse updateMember(@PathVariable Long memberId, @Valid @RequestBody MemberRequest request) {
        Member member = findMember(memberId);
        MemberType type = parseMemberType(request.type());
        validateExpiry(request.expiresAt());
        if (members.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), memberId)) {
            throw ApiException.conflict("EMAIL_ALREADY_USED", "A member with this email address already exists.",
                    "email");
        }
        member.update(request.name().trim(), request.email().trim(), type, request.expiresAt());
        members.flush();
        return toResponse(member);
    }

    @GetMapping("/members/{memberId}")
    public MemberResponse getMember(@PathVariable Long memberId) {
        return toResponse(findMember(memberId));
    }

    @DeleteMapping("/members/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteMember(@PathVariable Long memberId) {
        Member member = findMember(memberId);
        if (copies.existsByBorrowerIdAndStatus(memberId, CopyStatus.CHECKED_OUT)) {
            throw ApiException.conflict("MEMBER_HAS_CHECKED_OUT_COPIES",
                    "Member " + memberId + " still has copies checked out.", null);
        }
        reservations.findByMemberId(memberId).forEach(this::removeReservation);
        members.delete(member);
    }

    @GetMapping("/members")
    public List<MemberResponse> listMembers() {
        return members.findAll().stream().map(this::toResponse).toList();
    }

    @GetMapping("/copies/overdue")
    public List<OverdueEntry> overdue() {
        Instant now = clock.instant();
        return copies.findByStatusAndDueAtBeforeOrderByDueAtAscIdAsc(CopyStatus.CHECKED_OUT, now).stream()
                .map(c -> new OverdueEntry(c.getBook().getId(), c.getBook().getTitle(), c.getId(),
                        c.getBorrower().getId(), c.getBorrower().getName(), c.getDueAt(),
                        java.time.Duration.between(c.getDueAt(), now).toDays()))
                .toList();
    }

    @GetMapping("/copies/damaged")
    public List<CopyResponse> damaged() {
        return copies.findByConditionAndStatusNotOrderByIdAsc(CopyCondition.DAMAGED, CopyStatus.RETIRED).stream()
                .map(CopyResponse::of).toList();
    }

    private static CopyCondition parseCondition(String raw) {
        if (raw == null) {
            return CopyCondition.GOOD;
        }
        try {
            return CopyCondition.valueOf(raw);
        } catch (IllegalArgumentException e) {
            throw ApiException.invalid("Field 'condition' must be one of GOOD, WORN, DAMAGED.", "condition");
        }
    }

    @GetMapping("/copies/held")
    public List<HeldEntry> held() {
        copies.findByStatusOrderByHoldExpiresAtAscIdAsc(CopyStatus.HELD).stream()
                .map(c -> c.getBook().getId()).distinct().toList().forEach(this::expireHolds);
        return copies.findByStatusOrderByHoldExpiresAtAscIdAsc(CopyStatus.HELD).stream()
                .map(c -> new HeldEntry(c.getBook().getId(), c.getBook().getTitle(), c.getId(),
                        c.getHeldFor().getId(), c.getHeldFor().getName(), c.getHoldExpiresAt()))
                .toList();
    }

    @PostMapping("/copies/{copyId}/checkout")
    public CopyResponse checkout(@PathVariable Long copyId, @Valid @RequestBody CheckoutRequest request) {
        Copy copy = findCopy(copyId);
        Member member = members.findById(request.memberId())
                .orElseThrow(() -> ApiException.notFound("Member", request.memberId()));
        requireCheckoutable(copy, member);
        requireActive(member);
        if (hasOverdue(member.getId())) {
            throw ApiException.conflict("MEMBER_HAS_OVERDUE_COPIES",
                    "Member " + member.getId() + " has overdue copies and cannot borrow more.", "memberId");
        }
        if (isOverFeeLimit(balanceOf(member.getId()))) {
            throw ApiException.conflict("MEMBER_FEE_LIMIT_REACHED",
                    "Member " + member.getId() + " owes " + FEE_BLOCK_LIMIT + " or more in fees and cannot borrow.",
                    "memberId");
        }
        int loanLimit = member.getType().getLoanLimit();
        if (copies.countByBorrowerIdAndStatus(member.getId(), CopyStatus.CHECKED_OUT) >= loanLimit) {
            throw ApiException.conflict("LOAN_LIMIT_REACHED",
                    "Member " + member.getId() + " already has " + loanLimit + " copies checked out.",
                    "memberId");
        }
        Instant now = clock.instant();
        if (copy.getStatus() == CopyStatus.HELD) {
            reservations.findByCopyId(copyId).ifPresent(reservations::delete);
        }
        int days = request.loanDays() == null ? DEFAULT_LOAN_DAYS : request.loanDays();
        Instant due = now.plus(days, ChronoUnit.DAYS);
        copy.checkOut(member, now, due);
        loans.save(new Loan(copy, member.getId(), now, due));
        return CopyResponse.of(copy);
    }

    @GetMapping("/members/{memberId}/loans")
    public List<LoanResponse> memberLoans(@PathVariable Long memberId) {
        findMember(memberId);
        return loans.findByMemberIdOrderByCheckedOutAtDescIdDesc(memberId).stream().map(LoanResponse::of).toList();
    }

    @GetMapping("/copies/{copyId}/loans")
    public List<LoanResponse> copyLoans(@PathVariable Long copyId) {
        findCopy(copyId);
        return loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(copyId).stream().map(LoanResponse::of).toList();
    }

    @PostMapping("/copies/{copyId}/return")
    public CopyResponse giveBack(@PathVariable Long copyId,
            @RequestBody(required = false) ReturnRequest request) {
        CopyCondition condition = parseCondition(request == null ? null : request.condition());
        Copy copy = findCopy(copyId);
        requireCheckedOut(copy);
        Instant now = clock.instant();
        loans.findByCopyIdAndReturnedAtIsNull(copyId).ifPresent(l -> l.complete(now, condition));
        copy.giveBack(condition);
        holdForNext(copy, now);
        return CopyResponse.of(copy);
    }

    @PostMapping("/copies/{copyId}/renew")
    public CopyResponse renew(@PathVariable Long copyId) {
        Copy copy = findCopy(copyId);
        requireCheckedOut(copy);
        if (copy.getDueAt().isBefore(clock.instant())) {
            throw ApiException.conflict("LOAN_OVERDUE", "Copy " + copyId + " is overdue and cannot be renewed.",
                    null);
        }
        if (copy.getRenewals() >= MAX_RENEWALS) {
            throw ApiException.conflict("RENEWAL_LIMIT_REACHED",
                    "Copy " + copyId + " has already been renewed " + MAX_RENEWALS + " times.", null);
        }
        Instant due = copy.getDueAt().plus(RENEWAL_DAYS, ChronoUnit.DAYS);
        copy.renew(due);
        loans.findByCopyIdAndReturnedAtIsNull(copyId).ifPresent(l -> l.extend(due));
        return CopyResponse.of(copy);
    }

    @PostMapping("/copies/{copyId}/lost")
    public CopyResponse reportLost(@PathVariable Long copyId) {
        Copy copy = findCopy(copyId);
        requireCheckedOut(copy);
        Instant now = clock.instant();
        loans.findByCopyIdAndReturnedAtIsNull(copyId).ifPresent(l -> l.markLost(now, REPLACEMENT_FEE));
        copy.markLost();
        return CopyResponse.of(copy);
    }

    @PostMapping("/copies/{copyId}/retire")
    public CopyResponse retire(@PathVariable Long copyId) {
        Copy copy = findCopy(copyId);
        requireAvailable(copy);
        copy.retire();
        return CopyResponse.of(copy);
    }

    @PostMapping("/books/{bookId}/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse reserve(@PathVariable Long bookId, @Valid @RequestBody ReservationRequest request) {
        Book requested = findBook(bookId);
        if (request.editionBookId() != null) {
            Book edition = findBook(request.editionBookId());
            if (!requested.getTitle().equals(edition.getTitle())
                    || !requested.getAuthor().equals(edition.getAuthor())) {
                throw ApiException.invalid("Book " + edition.getId()
                        + " is not an edition of book " + bookId + ".", "editionBookId");
            }
        }
        Member member = members.findById(request.memberId())
                .orElseThrow(() -> ApiException.notFound("Member", request.memberId()));
        requireActive(member);
        if (copies.existsByBookIdAndStatus(bookId, CopyStatus.AVAILABLE)) {
            throw ApiException.conflict("COPY_AVAILABLE",
                    "Book " + bookId + " has an available copy and cannot be reserved.", null);
        }
        if (reservations.findByBookIdAndMemberId(bookId, member.getId()).isPresent()) {
            throw ApiException.conflict("ALREADY_RESERVED",
                    "Member " + member.getId() + " already has a reservation for book " + bookId + ".", "memberId");
        }
        Reservation saved = reservations.save(new Reservation(bookId, member.getId(), clock.instant()));
        return toResponse(saved);
    }

    @GetMapping("/books/{bookId}/reservations")
    public List<ReservationResponse> listReservations(@PathVariable Long bookId) {
        findBook(bookId);
        List<Reservation> queue = reservations.findByBookIdOrderByIdAsc(bookId);
        return java.util.stream.IntStream.range(0, queue.size()).mapToObj(i -> {
            Reservation r = queue.get(i);
            return new ReservationResponse(r.getId(), r.getBookId(), r.getMemberId(), r.getCreatedAt(), i + 1, otherEditionAvailable(r.getBookId()));
        }).toList();
    }

    @GetMapping("/books/{bookId}/reservations/{memberId}")
    public ReservationResponse getReservation(@PathVariable Long bookId, @PathVariable Long memberId) {
        return toResponse(findReservation(bookId, memberId));
    }

    @DeleteMapping("/books/{bookId}/reservations/{memberId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelReservation(@PathVariable Long bookId, @PathVariable Long memberId) {
        removeReservation(findReservation(bookId, memberId));
    }

    private void removeReservation(Reservation reservation) {
        reservations.delete(reservation);
        Long copyId = reservation.getCopyId();
        if (copyId != null) {
            copies.findById(copyId).ifPresent(copy -> holdForNext(copy, clock.instant()));
        }
    }

    private void holdForNext(Copy copy, Instant start) {
        reservations.flush();
        List<Reservation> waiting = reservations.findByBookIdAndCopyIdIsNullOrderByIdAsc(copy.getBook().getId());
        if (waiting.isEmpty()) {
            copy.release();
            return;
        }
        Reservation next = waiting.get(0);
        copy.hold(findMember(next.getMemberId()), start.plus(HOLD_DAYS, ChronoUnit.DAYS));
        next.setCopyId(copy.getId());
    }

    private void expireHolds(Long bookId) {
        Instant now = clock.instant();
        for (Copy copy : copies.findByBookIdAndStatus(bookId, CopyStatus.HELD)) {
            while (copy.getStatus() == CopyStatus.HELD && !now.isBefore(copy.getHoldExpiresAt())) {
                Instant expiredAt = copy.getHoldExpiresAt();
                reservations.findByCopyId(copy.getId()).ifPresent(reservations::delete);
                holdForNext(copy, expiredAt);
            }
        }
    }

    private Reservation findReservation(Long bookId, Long memberId) {
        findBook(bookId);
        findMember(memberId);
        return reservations.findByBookIdAndMemberId(bookId, memberId)
                .orElseThrow(() -> ApiException.notFound("Reservation", memberId));
    }

    private ReservationResponse toResponse(Reservation r) {
        long position = reservations.countByBookIdAndIdLessThan(r.getBookId(), r.getId()) + 1;
        return new ReservationResponse(r.getId(), r.getBookId(), r.getMemberId(), r.getCreatedAt(), position,
                otherEditionAvailable(r.getBookId()));
    }

    private boolean otherEditionAvailable(Long bookId) {
        Book book = findBook(bookId);
        return books.findByTitleAndAuthor(book.getTitle(), book.getAuthor()).stream()
                .anyMatch(b -> !b.getId().equals(bookId)
                        && copies.existsByBookIdAndStatus(b.getId(), CopyStatus.AVAILABLE));
    }

    private Book findBook(Long id) {
        Book book = books.findById(id).orElseThrow(() -> ApiException.notFound("Book", id));
        expireHolds(id);
        return book;
    }

    private Member findMember(Long id) {
        return members.findById(id).orElseThrow(() -> ApiException.notFound("Member", id));
    }

    private Copy findCopy(Long id) {
        Copy copy = copies.findById(id).orElseThrow(() -> ApiException.notFound("Copy", id));
        expireHolds(copy.getBook().getId());
        return copy;
    }

    private void rejectDuplicateEmail(String email) {
        if (members.existsByEmailIgnoreCase(email.trim())) {
            throw ApiException.conflict("EMAIL_ALREADY_USED", "A member with this email address already exists.",
                    "email");
        }
    }

    private void rejectRetired(Copy copy) {
        if (copy.isRetired()) {
            throw ApiException.conflict("COPY_RETIRED", "Copy " + copy.getId() + " is retired.", null);
        }
    }

    private void requireAvailable(Copy copy) {
        rejectRetired(copy);
        if (!copy.isAvailable()) {
            throw ApiException.conflict("COPY_NOT_AVAILABLE", "Copy " + copy.getId() + " is not available.", null);
        }
    }

    private void requireCheckoutable(Copy copy, Member member) {
        if (copy.getStatus() == CopyStatus.HELD) {
            if (!copy.getHeldFor().getId().equals(member.getId())) {
                throw ApiException.conflict("COPY_HELD",
                        "Copy " + copy.getId() + " is held for another member.", "memberId");
            }
            return;
        }
        requireAvailable(copy);
    }

    private void requireCheckedOut(Copy copy) {
        rejectRetired(copy);
        if (copy.getStatus() != CopyStatus.CHECKED_OUT) {
            throw ApiException.conflict("COPY_NOT_CHECKED_OUT", "Copy " + copy.getId() + " is not checked out.",
                    null);
        }
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> handleApi(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(new ErrorResponse(e.getCode(), e.getMessage(), e.getField()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        var error = e.getBindingResult().getFieldErrors().stream().findFirst().orElse(null);
        String field = error == null ? null : error.getField();
        String detail = error == null ? "is invalid" : error.getDefaultMessage();
        return badRequest("VALIDATION_FAILED", (field == null ? "Request" : "Field '" + field + "'") + " " + detail
                + ".", field);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
        return badRequest("MALFORMED_REQUEST", "The request body is missing or is not valid JSON.", null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return badRequest("INVALID_PARAMETER", "Parameter '" + e.getName() + "' has an invalid value.", e.getName());
    }

    private ResponseEntity<ErrorResponse> badRequest(String code, String message, String field) {
        return ResponseEntity.badRequest().body(new ErrorResponse(code, message, field));
    }
}
