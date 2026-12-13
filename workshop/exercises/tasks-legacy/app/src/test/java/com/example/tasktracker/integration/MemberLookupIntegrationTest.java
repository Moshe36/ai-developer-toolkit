package com.example.tasktracker.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.support.FixedClockTestConfig;
import com.example.tasktracker.web.dto.CreateMemberRequest;

@SpringBootTest
@Import(FixedClockTestConfig.class)
class MemberLookupIntegrationTest {

    @Autowired
    private MemberService memberService;
    @Autowired
    private TaskRepository taskRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private MemberRepository memberRepository;

    @BeforeEach
    void clean() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void getReturnsTheSameViewAsTheListEntry() {
        var created = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));

        assertThat(memberService.get(created.id())).isEqualTo(created);
        assertThat(memberService.list()).containsExactly(memberService.get(created.id()));
    }

    @Test
    void getOfUnknownMemberIsNotFound() {
        assertThatThrownBy(() -> memberService.get(404L)).isInstanceOf(NotFoundException.class);
    }
}
