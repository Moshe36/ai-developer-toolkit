package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.domain.MemberType;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class LoanLimitByTypeConfigurationTest {

    @Autowired
    LendingRulesProperties properties;

    @Autowired
    LoanLimitRule rule;

    @Test
    void applicationYmlBindsTheLimitsByType() {
        assertThat(properties.getMemberLimit().getByType()).containsEntry(MemberType.SENIOR, 8)
                .containsEntry(MemberType.STAFF, 12);
    }

    @Test
    void ruleBeanUsesTheBoundLimits() {
        assertThat(rule.maxCheckedOut(MemberType.STANDARD)).isEqualTo(5);
        assertThat(rule.maxCheckedOut(MemberType.SENIOR)).isEqualTo(8);
        assertThat(rule.maxCheckedOut(MemberType.STAFF)).isEqualTo(12);
    }
}
