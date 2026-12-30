package com.example.tasktracker.wip;

/**
 * Looks up the current WIP limit of one member.
 */
public interface MemberWipLimitResolver {

    int limitOf(Long memberId);
}