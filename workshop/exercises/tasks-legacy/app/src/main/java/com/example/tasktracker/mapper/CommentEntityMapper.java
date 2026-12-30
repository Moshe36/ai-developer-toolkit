package com.example.tasktracker.mapper;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.domain.Task;

@Component
public class CommentEntityMapper {

    public Comment toEntity(NewComment newComment, Task task, Member author) {
        Comment entity = new Comment();
        entity.setTask(task);
        entity.setAuthor(author);
        entity.setText(newComment.text());
        entity.setCreatedAt(newComment.createdAt());
        return entity;
    }
}
