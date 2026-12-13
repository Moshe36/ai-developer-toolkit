package com.example.tasktracker.service;

import com.example.tasktracker.domain.TaskStatus;

public enum WorkloadBucket {
    OPEN,
    DONE;

    public static WorkloadBucket of(TaskStatus status) {
        switch (status) {
            case TODO:
            case IN_PROGRESS:
                return OPEN;
            case DONE:
                return DONE;
            default:
                throw new IllegalArgumentException("Unknown task status: " + status);
        }
    }
}