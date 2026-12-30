package com.example.tasktracker.wip;

import com.example.tasktracker.exception.ConflictException;
import com.example.tasktracker.common.Constants;

public class WipLimitReachedException extends ConflictException {

    public WipLimitReachedException(Long memberId, int limit) {
        super(Constants.ErrorCodes.WIP_LIMIT_REACHED,
                "Member " + memberId + " already has " + limit + " tasks in progress.", null);
    }
}