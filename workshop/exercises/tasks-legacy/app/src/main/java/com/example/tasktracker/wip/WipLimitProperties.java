package com.example.tasktracker.wip;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.example.tasktracker.common.Constants;

@ConfigurationProperties(prefix = "tasktracker.wip")
public record WipLimitProperties(Integer maxInProgressPerMember) {

    public WipLimitProperties {
        maxInProgressPerMember = maxInProgressPerMember == null
                ? Constants.Limits.DEFAULT_MAX_IN_PROGRESS_PER_MEMBER
                : maxInProgressPerMember;
        if (maxInProgressPerMember < Constants.Limits.MIN_WIP_LIMIT
                || maxInProgressPerMember > Constants.Limits.MAX_WIP_LIMIT) {
            throw new IllegalArgumentException("tasktracker.wip.max-in-progress-per-member must be between "
                    + Constants.Limits.MIN_WIP_LIMIT + " and " + Constants.Limits.MAX_WIP_LIMIT);
        }
    }
}