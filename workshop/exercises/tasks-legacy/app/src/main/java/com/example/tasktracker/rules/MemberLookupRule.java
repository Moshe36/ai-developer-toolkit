package com.example.tasktracker.rules;

import com.example.tasktracker.service.MemberLookupQuery;

public interface MemberLookupRule {

    void check(MemberLookupQuery query);
}
