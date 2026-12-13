package com.example.tasktracker.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;

class MemberWipLimitRuleChainTest {

    private final MemberWipLimitRuleChain chain = new MemberWipLimitRuleChain(List.of(new MemberWipLimitRangeRule()));

    @Test
    void acceptsBoundsAndRejectsOutsideThem() {
        assertEquals(1, chain.check(1));
        assertEquals(20, chain.check(20));
        assertThrows(ValidationFailedException.class, () -> chain.check(0));
        assertThrows(ValidationFailedException.class, () -> chain.check(21));
    }
}