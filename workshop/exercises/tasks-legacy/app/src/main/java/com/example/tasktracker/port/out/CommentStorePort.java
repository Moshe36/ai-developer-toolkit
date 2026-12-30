package com.example.tasktracker.port.out;

import java.util.List;

import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.web.dto.CommentView;

public interface CommentStorePort {

    CommentView save(NewComment comment);

    List<CommentView> findByTask(Long taskId);
}
