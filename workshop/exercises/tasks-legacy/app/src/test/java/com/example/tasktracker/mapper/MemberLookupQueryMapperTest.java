package com.example.tasktracker.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.example.tasktracker.service.MemberLookupQuery;

class MemberLookupQueryMapperTest {

    @Test
    void wrapsMemberId() {
        assertThat(new MemberLookupQueryMapper().toQuery(7L)).isEqualTo(new MemberLookupQuery(7L));
    }
}
