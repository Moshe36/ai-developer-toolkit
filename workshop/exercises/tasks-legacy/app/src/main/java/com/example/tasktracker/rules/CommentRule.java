package com.example.tasktracker.rules;

import com.example.tasktracker.service.CommentCreateCommand;

public interface CommentRule {

    void check(CommentCreateCommand command);
}
