package com.example.library.history;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import com.example.library.domain.Loan;
import com.example.library.repository.LoanRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoanHistoryServiceImplTest {

    @Autowired
    LoanHistoryService service;

    @Autowired
    LoanRepository loans;

    private final Instant out = Instant.parse("2026-12-01T10:00:00Z");
    private final Instant due = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void openThenCloseKeepsOneRecord() {
        Loan opened = service.open(9001L, 1L, out, due);
        assertThat(opened.getReturnedAt()).isNull();

        Loan closed = service.close(9001L, Instant.parse("2026-12-02T10:00:00Z"));

        assertThat(closed.getId()).isEqualTo(opened.getId());
        assertThat(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(9001L)).hasSize(1);
        assertThat(loans.findByCopyIdAndReturnedAtIsNull(9001L)).isEmpty();
    }

    @Test
    void extendMovesDueDateOfOpenRecordOnly() {
        Loan opened = service.open(9006L, 1L, out, due);

        Loan extended = service.extend(9006L, due.plusSeconds(86400));

        assertThat(extended.getId()).isEqualTo(opened.getId());
        assertThat(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(9006L)).hasSize(1)
                .allSatisfy(l -> assertThat(l.getDueAt()).isEqualTo(due.plusSeconds(86400)));
        service.close(9006L, out.plusSeconds(60));
        assertThatThrownBy(() -> service.extend(9006L, due)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void secondOpenLoanForSameCopyIsRefused() {
        service.open(9002L, 1L, out, due);

        assertThatThrownBy(() -> service.open(9002L, 2L, out, due)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void closeWithoutOpenLoanIsRefused() {
        assertThatThrownBy(() -> service.close(9003L, out)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void historyIsNewestFirstPerCopyAndPerMember() {
        service.open(9004L, 77L, out, due);
        service.close(9004L, out.plusSeconds(60));
        service.open(9004L, 77L, out.plusSeconds(3600), due);
        service.open(9005L, 77L, out.plusSeconds(7200), due);

        assertThat(loans.findByCopyIdOrderByCheckedOutAtDescIdDesc(9004L)).extracting(Loan::getCheckedOutAt)
                .containsExactly(out.plusSeconds(3600), out);
        assertThat(loans.findHistoryByMemberId(77L)).extracting(Loan::getCopyId).containsExactly(9005L, 9004L, 9004L);
    }
}
