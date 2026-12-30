package com.example.library.membertype;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.library.domain.MemberType;
import com.example.library.exception.InvalidFieldException;

import org.junit.jupiter.api.Test;

class MemberTypeResolverTest {

    private final MemberTypeResolver resolver = new MemberTypeResolver();

    @Test
    void missingTypeIsStandard() {
        assertTrue(resolver.accepts(null));
        assertEquals(MemberType.STANDARD, resolver.resolve(null));
    }

    @Test
    void knownNamesResolve() {
        assertEquals(MemberType.SENIOR, resolver.resolve("SENIOR"));
        assertEquals(MemberType.STAFF, resolver.resolve("STAFF"));
    }

    @Test
    void unknownNameIsRefusedOnTypeField() {
        assertFalse(resolver.accepts("senior"));
        InvalidFieldException e = assertThrows(InvalidFieldException.class, () -> resolver.resolve("senior"));
        assertEquals("type", e.getField());
    }
}
