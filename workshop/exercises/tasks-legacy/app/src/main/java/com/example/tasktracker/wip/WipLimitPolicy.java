package com.example.tasktracker.wip;

/**
 * Supplies the WIP limit given to members that are created without one of their own.
 */
public interface WipLimitPolicy {

    int defaultLimit();
}