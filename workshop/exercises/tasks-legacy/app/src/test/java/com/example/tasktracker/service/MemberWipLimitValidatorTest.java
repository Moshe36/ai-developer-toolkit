package com.example.tasktracker.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.ValidationFailedException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

class MemberWipLimitValidatorTest {

    private final ObjectMapper mapper = new ObjectMapper();

    private JsonNode json(String text) throws Exception {
        return mapper.readTree(text);
    }

    @Test
    void acceptsWholeNumbersInRange() throws Exception {
        assertEquals(1, MemberWipLimitValidator.parse(json("1")));
        assertEquals(20, MemberWipLimitValidator.parse(json("20")));
        assertEquals(7, MemberWipLimitValidator.parse(json("7.0")));
    }

    @Test
    void rejectsEverythingElseOnTheWipLimitField() throws Exception {
        for (String text : new String[] {"0", "21", "2.5", "\"3\"", "true", "null", "[]", "1e400"}) {
            ValidationFailedException e = assertThrows(ValidationFailedException.class,
                    () -> MemberWipLimitValidator.parse(json(text)));
            assertEquals("wipLimit", e.getField());
        }
        assertThrows(ValidationFailedException.class, () -> MemberWipLimitValidator.parse(null));
        assertThrows(ValidationFailedException.class, () -> MemberWipLimitValidator.validate(0));
        assertEquals(20, MemberWipLimitValidator.validate(20));
    }
}