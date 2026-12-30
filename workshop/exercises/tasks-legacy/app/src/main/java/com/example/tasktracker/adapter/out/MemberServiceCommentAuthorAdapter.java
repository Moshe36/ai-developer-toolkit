package com.example.tasktracker.adapter.out;

import org.springframework.stereotype.Component;

import com.example.tasktracker.common.Constants;
import com.example.tasktracker.port.out.CommentAuthorPort;
import com.example.tasktracker.service.MemberService;

@Component
public class MemberServiceCommentAuthorAdapter implements CommentAuthorPort {

    private final MemberService memberService;

    public MemberServiceCommentAuthorAdapter(MemberService memberService) {
        this.memberService = memberService;
    }

    @Override
    public void requireAuthor(Long authorId) {
        memberService.requireMember(authorId, Constants.Fields.AUTHOR_ID);
    }
}
