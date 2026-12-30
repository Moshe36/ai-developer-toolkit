package com.example.library.dto;

import com.example.library.validation.ValidCondition;

/** Optional body of a return; {@code condition} is kept as text so that an unknown value is a validation error. */
public record ReturnRequest(@ValidCondition String condition) {
}