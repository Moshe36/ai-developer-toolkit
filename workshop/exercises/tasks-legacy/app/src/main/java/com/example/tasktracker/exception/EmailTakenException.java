package com.example.tasktracker.exception;

import com.example.tasktracker.common.Constants;

public class EmailTakenException extends ConflictException {

    public EmailTakenException(String email) {
        super(Constants.ErrorCodes.EMAIL_TAKEN,
                "A member with email '" + email + "' already exists.", Constants.Fields.EMAIL);
    }
}
