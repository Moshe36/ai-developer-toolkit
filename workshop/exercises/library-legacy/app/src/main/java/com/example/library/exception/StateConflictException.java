package com.example.library.exception;

public class StateConflictException extends LibraryException {

    public StateConflictException(ErrorCode code, String message, String field) {
        super(code, message, field);
    }
}
