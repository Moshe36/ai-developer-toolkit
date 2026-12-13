package com.example.library.facade;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import com.example.library.balance.MemberBalanceResolver;
import com.example.library.domain.Copy;
import com.example.library.domain.CopyStatus;
import com.example.library.dto.CopyResponse;
import com.example.library.history.LoanHistoryService;
import com.example.library.lending.LendingService;
import com.example.library.lending.MemberBlockedResolver;
import com.example.library.mapper.BookMapper;
import com.example.library.mapper.CopyMapper;
import com.example.library.mapper.LoanMapper;
import com.example.library.mapper.MemberMapper;
import com.example.library.overdue.adapter.in.web.OverdueReportWebAdapter;
import com.example.library.service.BookService;
import com.example.library.service.CopyService;
import com.example.library.service.MemberService;

import org.junit.jupiter.api.Test;

class LibraryFacadeRenewMockTest {

    private final LendingService lendingService = mock(LendingService.class);
    private final CopyMapper copyMapper = mock(CopyMapper.class);

    private final LibraryFacade facade = new LibraryFacade(mock(BookService.class), mock(MemberService.class),
            mock(CopyService.class), lendingService, mock(BookMapper.class), mock(MemberMapper.class), copyMapper,
            mock(OverdueReportWebAdapter.class), mock(LoanHistoryService.class), mock(LoanMapper.class),
            mock(MemberBlockedResolver.class),
            mock(com.example.library.reservation.ReservationService.class),
            mock(com.example.library.reservation.ReservationMapper.class),
            mock(MemberBalanceResolver.class), mock(com.example.library.payment.PaymentService.class),
            mock(com.example.library.payment.PaymentMapper.class),
            mock(com.example.library.summary.MemberSummaryService.class),
            mock(com.example.library.summary.MemberSummaryMapper.class),
            mock(com.example.library.popular.PopularBooksService.class),
            mock(com.example.library.popular.PopularBooksMapper.class),
            mock(com.example.library.pickup.adapter.in.web.HeldCopiesWebAdapter.class),
            mock(com.example.library.mapper.ReturnMapper.class),
            mock(com.example.library.damaged.DamagedCopiesService.class));

    @Test
    void renewMapsTheRenewedCopyReturnedByTheLendingService() {
        Copy renewed = new Copy();
        CopyResponse response = new CopyResponse(7L, 3L, CopyStatus.CHECKED_OUT, 9L,
                Instant.parse("2026-12-03T08:51:55Z"), Instant.parse("2026-12-31T08:51:55Z"), 1);
        when(lendingService.renew(7L)).thenReturn(renewed);
        when(copyMapper.toResponse(renewed)).thenReturn(response);

        assertThat(facade.renew(7L)).isSameAs(response);
        verify(lendingService).renew(7L);
        verify(copyMapper).toResponse(renewed);
    }
}
