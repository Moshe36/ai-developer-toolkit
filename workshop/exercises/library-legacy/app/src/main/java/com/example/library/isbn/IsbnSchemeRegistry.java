package com.example.library.isbn;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public class IsbnSchemeRegistry {

    private final Map<Integer, IsbnScheme> byLength;

    public IsbnSchemeRegistry(List<IsbnScheme> schemes) {
        this.byLength = schemes.stream()
                .collect(Collectors.toUnmodifiableMap(IsbnScheme::length, Function.identity()));
    }

    public Optional<IsbnScheme> forLength(int length) {
        return Optional.ofNullable(byLength.get(length));
    }
}
