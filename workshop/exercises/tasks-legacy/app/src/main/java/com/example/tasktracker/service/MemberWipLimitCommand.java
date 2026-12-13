package com.example.tasktracker.service;

public record MemberWipLimitCommand(Long memberId, int wipLimit) {
}