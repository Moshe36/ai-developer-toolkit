package com.example.library.membertype;

import com.example.library.domain.MemberType;

/** Turns the type text of a member request into a {@link MemberType}. */
public interface MemberTypeResolving {

    boolean accepts(String name);

    MemberType resolve(String name);
}
