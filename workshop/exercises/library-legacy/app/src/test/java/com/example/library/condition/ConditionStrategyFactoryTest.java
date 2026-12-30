package com.example.library.condition;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.library.domain.CopyCondition;

import org.junit.jupiter.api.Test;

class ConditionStrategyFactoryTest {

    private final ConditionStrategyFactory factory = new ConditionStrategyFactory();

    @Test
    void makesOneStrategyPerCondition() {
        assertThat(factory.createAll()).extracting(ConditionStrategy::condition)
                .containsExactly(CopyCondition.values());
    }

    @Test
    void strategyMatchesOnlyItsExactName() {
        ConditionStrategy worn = factory.create(CopyCondition.WORN);

        assertThat(worn.matches("WORN")).isTrue();
        assertThat(worn.matches("worn")).isFalse();
        assertThat(worn.matches(null)).isFalse();
    }

    @Test
    void registryFindsStrategiesByName() {
        ConditionStrategyRegistry registry = new ConditionStrategyRegistry(factory);

        assertThat(registry.find("DAMAGED")).get().extracting(ConditionStrategy::condition)
                .isEqualTo(CopyCondition.DAMAGED);
        assertThat(registry.find("BROKEN")).isEmpty();
    }
}
