package com.example.tasktracker.wip;

import org.springframework.stereotype.Component;


@Component
public class ConfiguredWipLimitPolicy implements WipLimitPolicy {

    private final WipLimitProperties properties;

    public ConfiguredWipLimitPolicy(WipLimitProperties properties) {
        this.properties = properties;
    }

    @Override
    public int defaultLimit() {
        return properties.maxInProgressPerMember();
    }
}