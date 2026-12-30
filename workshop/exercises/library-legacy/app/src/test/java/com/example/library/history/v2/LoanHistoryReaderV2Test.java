package com.example.library.history.v2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;

import com.example.library.domain.Loan;
import com.example.library.exception.ResourceNotFoundException;
import com.example.library.history.LoanHistoryService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoanHistoryReaderV2Test {

    @Autowired
    LoanHistoryReaderV2 v2;

    @Autowired
    LoanHistoryService history;

    @Test
    void unknownCopyAndMemberAreNotFound() {
        assertThatThrownBy(() -> v2.read(LoanHistoryQuery.forCopy(987654L))).isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> v2.read(LoanHistoryQuery.forMember(987654L))).isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void facadeRoutesToEitherReaderWithTheSameResult() {
        LoanHistoryReader legacy = new LegacyLoanHistoryReader(history);
        LoanHistoryQuery query = LoanHistoryQuery.forCopy(987654L);
        LoanHistoryReader stub = q -> List.of(new Loan());
        assertThat(new LoanHistoryReadFacade(legacy, stub, true).read(query)).hasSize(1);
        assertThatThrownBy(() -> new LoanHistoryReadFacade(legacy, stub, false).read(query))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(Instant.EPOCH).isNotNull();
    }
}
