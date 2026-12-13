package com.example.tasktracker.port.out;

public interface CommentEventPort {

    void commentAdded(Long commentId, Long taskId, Long authorId);

    void commentsListed(Long taskId, int count);
}
