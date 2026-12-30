package com.example.tasktracker.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.exception.InvalidParameterException;
import com.example.tasktracker.service.MemberLookupQuery;

class MemberLookupRuleChainTest {

    private final MemberLookupRuleChain chain = new MemberLookupRuleChain(List.of(new MemberIdRequiredRule()));

    @Test
    void acceptsQueryWithId() {
        MemberLookupQuery query = new MemberLookupQuery(1L);
        assertThat(chain.check(query)).isSameAs(query);
    }

    @Test
    void rejectsMissingIdAsInvalidParameterOnId() {
        assertThatThrownBy(() -> chain.check(new MemberLookupQuery(null)))
                .isInstanceOfSatisfying(InvalidParameterException.class,
                        e -> assertThat(e.getField()).isEqualTo("id"));
    }
}
