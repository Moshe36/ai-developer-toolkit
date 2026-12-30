package com.example.tasktracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import com.example.tasktracker.common.Constants;

@ConfigurationProperties(prefix = "tasktracker.reports")
public record ReportProperties(Integer maxRangeDays) {

    public ReportProperties {
        maxRangeDays = maxRangeDays == null ? Constants.Limits.DEFAULT_REPORT_MAX_RANGE_DAYS : maxRangeDays;
        if (maxRangeDays < 1) {
            throw new IllegalArgumentException("tasktracker.reports.max-range-days must be at least 1");
        }
    }
}
