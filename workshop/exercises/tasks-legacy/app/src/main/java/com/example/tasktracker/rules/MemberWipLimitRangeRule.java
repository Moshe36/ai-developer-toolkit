package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.ValidationFailedException;

@Component
public class MemberWipLimitRangeRule implements MemberWipLimitRule {

    @Override
    public void check(int wipLimit) {
        if (wipLimit < Constants.Limits.MIN_WIP_LIMIT || wipLimit > Constants.Limits.MAX_WIP_LIMIT) {
            throw new ValidationFailedException("Field '" + Constants.Fields.WIP_LIMIT + "' must be between "
                    + Constants.Limits.MIN_WIP_LIMIT + " and " + Constants.Limits.MAX_WIP_LIMIT + ".",
                    Constants.Fields.WIP_LIMIT);
        }
    }
}