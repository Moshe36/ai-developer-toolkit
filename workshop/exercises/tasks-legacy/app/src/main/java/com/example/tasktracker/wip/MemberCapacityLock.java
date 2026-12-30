package com.example.tasktracker.wip;

/**
 * Serialises concurrent capacity decisions for one member until the surrounding transaction ends.
 */
public interface MemberCapacityLock {

    void acquire(Long memberId);
}