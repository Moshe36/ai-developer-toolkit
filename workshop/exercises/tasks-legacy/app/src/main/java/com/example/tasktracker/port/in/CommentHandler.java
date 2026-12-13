package com.example.tasktracker.port.in;

public interface CommentHandler<I, O> {

    Class<I> inputType();

    O handle(I input);
}
