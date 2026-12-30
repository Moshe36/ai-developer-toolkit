package com.example.tasktracker.service;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.common.FieldValidationUtils;

public final class MemberEmailValidator {

    private MemberEmailValidator() {
    }

    public static String validate(String email) {
        return FieldValidationUtils.requireNotBlank(email, Constants.Fields.EMAIL);
    }
}
