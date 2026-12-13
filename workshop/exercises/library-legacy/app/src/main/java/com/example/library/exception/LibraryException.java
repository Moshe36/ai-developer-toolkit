package com.example.library.exception;

public abstract class LibraryException extends RuntimeException {

    private final ErrorCode code;
    private final String field;

    protected LibraryException(ErrorCode code, String message, String field) {
        super(message);
        this.code = code;
        this.field = field;
    }

    public ErrorCode getCode() {
        return code;
    }

    public String getField() {
        return field;
    }
}
