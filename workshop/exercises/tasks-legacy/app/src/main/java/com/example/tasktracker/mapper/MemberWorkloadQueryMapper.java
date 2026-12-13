package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.MemberWorkloadQuery;

@Component
public class MemberWorkloadQueryMapper {

    public MemberWorkloadQuery toQuery() {
        return new MemberWorkloadQuery();
    }
}