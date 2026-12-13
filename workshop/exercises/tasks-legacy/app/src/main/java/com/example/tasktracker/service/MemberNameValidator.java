package com.example.tasktracker.service;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.common.FieldValidationUtils;

public final class MemberNameValidator {

    private MemberNameValidator() {
    }

    public static String validate(String name) {
        return FieldValidationUtils.requireNotBlank(name, Constants.Fields.NAME);
    }
}
