package com.example.library.condition;

import com.example.library.domain.CopyCondition;

/** Strategy that accepts exactly the upper-case name of its condition. */
public class NamedConditionStrategy extends AbstractConditionStrategy {

    public NamedConditionStrategy(CopyCondition condition) {
        super(condition);
    }
}
