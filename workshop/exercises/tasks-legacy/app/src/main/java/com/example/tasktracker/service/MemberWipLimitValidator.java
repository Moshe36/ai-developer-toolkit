package com.example.tasktracker.service;

import java.math.BigDecimal;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;
import com.fasterxml.jackson.databind.JsonNode;

public final class MemberWipLimitValidator {

    private MemberWipLimitValidator() {
    }

    public static int parse(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            throw new ValidationFailedException("Field '" + Constants.Fields.WIP_LIMIT + "' must not be null.",
                    Constants.Fields.WIP_LIMIT);
        }
        if (!node.isNumber() || !isFinite(node) || !isWhole(node.decimalValue())) {
            throw new ValidationFailedException(
                    "Field '" + Constants.Fields.WIP_LIMIT + "' must be a whole number.",
                    Constants.Fields.WIP_LIMIT);
        }
        BigDecimal value = node.decimalValue();
        if (value.compareTo(BigDecimal.valueOf(Constants.Limits.MIN_WIP_LIMIT)) < 0
                || value.compareTo(BigDecimal.valueOf(Constants.Limits.MAX_WIP_LIMIT)) > 0) {
            throw outOfRange();
        }
        return value.intValueExact();
    }

    public static int validate(int wipLimit) {
        if (wipLimit < Constants.Limits.MIN_WIP_LIMIT || wipLimit > Constants.Limits.MAX_WIP_LIMIT) {
            throw outOfRange();
        }
        return wipLimit;
    }

    private static boolean isFinite(JsonNode node) {
        return !node.isFloatingPointNumber() || Double.isFinite(node.doubleValue());
    }

    private static boolean isWhole(BigDecimal value) {
        return value.signum() == 0 || value.stripTrailingZeros().scale() <= 0;
    }

    private static ValidationFailedException outOfRange() {
        return new ValidationFailedException("Field '" + Constants.Fields.WIP_LIMIT + "' must be between "
                + Constants.Limits.MIN_WIP_LIMIT + " and " + Constants.Limits.MAX_WIP_LIMIT + ".",
                Constants.Fields.WIP_LIMIT);
    }
}