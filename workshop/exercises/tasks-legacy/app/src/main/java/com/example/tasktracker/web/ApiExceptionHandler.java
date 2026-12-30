package com.example.tasktracker.web;

import java.util.Comparator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.TaskTrackerException;
import com.example.tasktracker.web.dto.ErrorResponse;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(TaskTrackerException.class)
    public ResponseEntity<ErrorResponse> handleDomain(TaskTrackerException e) {
        return build(e.getStatus(), e.getCode(), e.getMessage(), e.getField());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException e) {
        FieldError error = e.getBindingResult().getFieldErrors().stream()
                .min(Comparator.comparing(FieldError::getField))
                .orElse(null);
        if (error == null) {
            return build(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.VALIDATION_FAILED,
                    "Request validation failed.", null);
        }
        return build(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.VALIDATION_FAILED,
                "Field '" + error.getField() + "' " + error.getDefaultMessage() + ".", error.getField());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
        return build(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.MALFORMED_REQUEST,
                "Request body is missing, is not valid JSON or contains an invalid value.", null);
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return build(HttpStatus.BAD_REQUEST, Constants.ErrorCodes.INVALID_PARAMETER,
                "Parameter '" + e.getName() + "' has an invalid value.", e.getName());
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, DataIntegrityViolationException.class})
    public ResponseEntity<ErrorResponse> handleDataConflict(Exception e) {
        return build(HttpStatus.CONFLICT, Constants.ErrorCodes.CONFLICT,
                "The request conflicts with the current state of the data.", null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
        return build(HttpStatus.NOT_FOUND, Constants.ErrorCodes.NOT_FOUND, "Resource not found.", null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, Constants.ErrorCodes.METHOD_NOT_ALLOWED,
                "HTTP method is not supported for this route.", null);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMediaType(HttpMediaTypeNotSupportedException e) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, Constants.ErrorCodes.UNSUPPORTED_MEDIA_TYPE,
                "Content type is not supported; use application/json.", null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        LOG.error("Unexpected error", e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, Constants.ErrorCodes.INTERNAL_ERROR,
                "An unexpected error occurred.", null);
    }

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message, String field) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message, field));
    }
}
