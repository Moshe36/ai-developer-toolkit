package com.example.tasktracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "tasktracker.features")
public record FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2,
        boolean taskCountsV2, boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2,
        boolean searchTextV2, boolean memberWipLimitV2, boolean commentV2, boolean completedTasksV2, boolean memberEmailV2) {

    @ConstructorBinding
    public FeatureProperties {
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2, boolean searchTextV2,
            boolean memberWipLimitV2, boolean commentV2, boolean completedTasksV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, memberLookupV2,
                searchTextV2, memberWipLimitV2, commentV2, completedTasksV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2, boolean searchTextV2,
            boolean memberWipLimitV2, boolean commentV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, memberLookupV2,
                searchTextV2, memberWipLimitV2, commentV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2, boolean searchTextV2,
            boolean memberWipLimitV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, memberLookupV2,
                searchTextV2, memberWipLimitV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2, boolean searchTextV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, memberLookupV2,
                searchTextV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2, boolean memberLookupV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, memberLookupV2,
                false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2, boolean memberNameV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, memberNameV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2,
            boolean memberWorkloadV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, memberWorkloadV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2, boolean taskCountsV2) {
        this(searchV2, descriptionV2, overdueV2, taskCountsV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2, boolean overdueV2) {
        this(searchV2, descriptionV2, overdueV2, false);
    }

    public FeatureProperties(boolean searchV2, boolean descriptionV2) {
        this(searchV2, descriptionV2, false);
    }

    public FeatureProperties(boolean searchV2) {
        this(searchV2, false, false);
    }
}
