package com.example.library.web;

import com.example.library.exception.ErrorCode;

public record ApiError(String code, String message, String field) {

    public static ApiError of(ErrorCode code, String message, String field) {
        return new ApiError(code.name(), message, field);
    }
}
