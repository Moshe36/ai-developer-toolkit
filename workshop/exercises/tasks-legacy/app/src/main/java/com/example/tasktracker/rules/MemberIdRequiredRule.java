package com.example.tasktracker.rules;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.MemberLookupQuery;

@Component
public class MemberIdRequiredRule implements MemberLookupRule {

    @Override
    public void check(MemberLookupQuery query) {
        if (query == null || query.memberId() == null) {
            throw new InvalidParameterException("Parameter 'id' has an invalid value.", Constants.Fields.ID);
        }
    }
}
