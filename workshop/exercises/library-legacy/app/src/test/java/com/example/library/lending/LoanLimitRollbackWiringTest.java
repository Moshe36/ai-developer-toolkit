package com.example.library.lending;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

@SpringBootTest
class LoanLimitRollbackWiringTest {

    @Autowired
    ApplicationContext context;

    @Test
    void loanLimitPolicyIsTheOnlyRuleBean() {
        Map<String, LoanLimitRule> rules = context.getBeansOfType(LoanLimitRule.class);
        assertThat(rules).hasSize(1);
        assertThat(rules.values().iterator().next()).isInstanceOf(LoanLimitPolicy.class);
    }

    @Test
    void factoryBuildsTheCountingChecker() {
        LoanLimitChecker checker = LoanLimitCheckerFactory.counting(
                org.mockito.Mockito.mock(com.example.library.service.CopyService.class),
                context.getBean(LoanLimitRule.class));
        assertThat(checker).isInstanceOf(CountingLoanLimitChecker.class);
    }
}
