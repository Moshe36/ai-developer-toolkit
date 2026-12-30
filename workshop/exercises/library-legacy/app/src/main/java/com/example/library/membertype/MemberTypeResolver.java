package com.example.library.membertype;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.example.library.constants.MemberTypeConstants;
import com.example.library.domain.MemberType;
import com.example.library.exception.InvalidFieldException;

import org.springframework.stereotype.Component;

/**
 * A missing type is the default ({@code STANDARD}); anything that is not exactly a known name is refused with
 * {@code 400 VALIDATION_FAILED} on {@code type}.
 */
@Component
public class MemberTypeResolver implements MemberTypeResolving {

    private final Map<String, MemberType> byName = Arrays.stream(MemberType.values())
            .collect(Collectors.toUnmodifiableMap(MemberType::name, Function.identity()));

    @Override
    public boolean accepts(String name) {
        return name == null || byName.containsKey(name);
    }

    @Override
    public MemberType resolve(String name) {
        if (name == null) {
            return MemberTypeConstants.DEFAULT_TYPE;
        }
        MemberType found = byName.get(name);
        if (found == null) {
            throw new InvalidFieldException(MemberTypeConstants.FIELD, MemberTypeConstants.INVALID_TYPE_MESSAGE);
        }
        return found;
    }
}
