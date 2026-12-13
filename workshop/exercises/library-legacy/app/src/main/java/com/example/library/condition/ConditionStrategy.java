package com.example.library.condition;

import com.example.library.domain.CopyCondition;

/** Recognises one condition name in a return request. */
public interface ConditionStrategy {

    CopyCondition condition();

    boolean matches(String name);
}
