package com.example.tasktracker.repository;

import com.example.tasktracker.domain.TaskStatus;

public interface MemberStatusCount {

    Long getMemberId();

    TaskStatus getStatus();

    Long getTotal();
}