package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.web.dto.CommentView;

@Component
public class CommentMapper {

    private final MemberMapper memberMapper;

    public CommentMapper(MemberMapper memberMapper) {
        this.memberMapper = memberMapper;
    }

    public CommentView toView(Comment comment) {
        return new CommentView(comment.getId(), comment.getTask().getId(), memberMapper.toView(comment.getAuthor()),
                comment.getText(), comment.getCreatedAt());
    }
}
