package com.example.library.condition;

import com.example.library.domain.CopyCondition;

/** Turns the condition text of a return request into a {@link CopyCondition}; implemented by the legacy and V2 resolvers. */
public interface ConditionResolving {

    boolean accepts(String name);

    CopyCondition resolve(String name);
}
