package com.example.library.web;

import com.example.library.exception.LibraryException;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

@ControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DomainExceptionAdvice {

    @ExceptionHandler(LibraryException.class)
    public ResponseEntity<ApiError> handleLibraryException(LibraryException ex) {
        return ResponseEntity.status(ex.getCode().status())
                .contentType(MediaType.APPLICATION_JSON)
                .body(ApiError.of(ex.getCode(), ex.getMessage(), ex.getField()));
    }
}
