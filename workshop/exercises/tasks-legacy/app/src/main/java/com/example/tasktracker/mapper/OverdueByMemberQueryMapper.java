package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.service.OverdueByMemberQuery;

@Component
public class OverdueByMemberQueryMapper {

    public OverdueByMemberQuery toQuery() {
        return new OverdueByMemberQuery();
    }
}
