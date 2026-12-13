package com.example.library.reservation;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.example.library.reservation.ReservationConstants;
import com.example.library.reservation.Reservation;
import com.example.library.reservation.ReservationCancelledEvent;
import com.example.library.reservation.ReservationCreatedEvent;
import com.example.library.exception.InvalidFieldException;
import com.example.library.lending.Processor;
import com.example.library.domain.Book;
import com.example.library.membership.MembershipExpiryPolicy;
import com.example.library.membership.MembershipExpiryPolicyFactory;
import com.example.library.repository.BookRepository;
import com.example.library.repository.CopyRepository;
import com.example.library.reservation.ReservationRepository;
import com.example.library.service.AbstractBaseEntityServiceImpl;
import com.example.library.service.BookService;
import com.example.library.service.MemberService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReservationServiceImpl extends AbstractBaseEntityServiceImpl<Reservation, Long>
        implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final BookService bookService;
    private final MemberService memberService;
    private final Processor<ReserveCommand, ReserveCommand> reservationChain;
    private final QueuePositionCalculator positions;
    private final ReservationViewMapper viewMapper;
    private final EditionAvailabilityChecker editions;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final MembershipExpiryPolicy membership;

    public ReservationServiceImpl(ReservationRepository repository, CopyRepository copyRepository,
            BookService bookService, MemberService memberService, QueuePositionCalculator positions,
            ReservationViewMapper viewMapper, ApplicationEventPublisher events, Clock clock,
            BookRepository bookRepository, EditionAvailabilityChecker editions) {
        this(repository, copyRepository, bookService, memberService, positions, viewMapper, events, clock,
                bookRepository, editions, MembershipExpiryPolicyFactory.forClock(clock));
    }

    @Autowired
    public ReservationServiceImpl(ReservationRepository repository, CopyRepository copyRepository,
            BookService bookService, MemberService memberService, QueuePositionCalculator positions,
            ReservationViewMapper viewMapper, ApplicationEventPublisher events, Clock clock,
            BookRepository bookRepository, EditionAvailabilityChecker editions, MembershipExpiryPolicy membership) {
        super(repository, ReservationConstants.ENTITY_NAME);
        this.reservationRepository = repository;
        this.bookService = bookService;
        this.memberService = memberService;
        this.reservationChain = ReservationChainFactory.create(copyRepository, repository, bookRepository);
        this.editions = editions;
        this.positions = positions;
        this.viewMapper = viewMapper;
        this.events = events;
        this.clock = clock;
        this.membership = membership;
    }

    @Override
    @Transactional
    public ReservationView reserve(Long bookId, Long memberId) {
        return reserve(bookId, memberId, null);
    }

    @Override
    @Transactional
    public ReservationView reserve(Long bookId, Long memberId, Long editionBookId) {
        if (memberId == null) {
            throw new InvalidFieldException(ReservationConstants.FIELD_MEMBER_ID,
                    ReservationConstants.MEMBER_ID_MESSAGE);
        }
        Book book = bookService.getForShare(bookId);
        membership.verifyActive(memberService.getForShare(memberId));
        ReserveCommand checked = reservationChain.process(new ReserveCommand(bookId, memberId, editionBookId));

        Reservation reservation = new Reservation();
        reservation.setBookId(checked.bookId());
        reservation.setMemberId(checked.memberId());
        reservation.setCreatedAt(Instant.now(clock).truncatedTo(ChronoUnit.SECONDS));
        Reservation saved;
        try {
            saved = reservationRepository.saveAndFlush(reservation);
        } catch (DataIntegrityViolationException e) {
            // a concurrent request reserved the same book for the same member between the check and the insert
            throw SingleReservationStep.alreadyReserved(bookId, memberId);
        }
        events.publishEvent(new ReservationCreatedEvent(saved.getId(), bookId, memberId));
        return viewMapper.toView(saved, positions.positionOf(saved), editions.otherEditionAvailable(book));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReservationView> listForBook(Long bookId) {
        boolean otherEditionAvailable = editions.otherEditionAvailable(bookService.getRequired(bookId));
        List<ReservationView> queue = new ArrayList<>();
        for (Reservation reservation : reservationRepository.findByBookIdOrderByIdAsc(bookId)) {
            queue.add(viewMapper.toView(reservation, queue.size() + 1, otherEditionAvailable));
        }
        return queue;
    }

    @Override
    @Transactional(readOnly = true)
    public ReservationView getForMember(Long bookId, Long memberId) {
        Reservation reservation = findRequired(bookId, memberId);
        return viewMapper.toView(reservation, positions.positionOf(reservation),
                editions.otherEditionAvailable(bookService.getRequired(bookId)));
    }

    @Override
    @Transactional
    public void cancel(Long bookId, Long memberId) {
        Reservation reservation = findRequired(bookId, memberId);
        reservationRepository.delete(reservation);
        reservationRepository.flush();
        events.publishEvent(new ReservationCancelledEvent(reservation.getId(), bookId, memberId));
    }

    private Reservation findRequired(Long bookId, Long memberId) {
        bookService.getRequired(bookId);
        memberService.getRequired(memberId);
        return reservationRepository.findByBookIdAndMemberId(bookId, memberId)
                .orElseThrow(() -> new ReservationNotFoundException(bookId, memberId));
    }
}
