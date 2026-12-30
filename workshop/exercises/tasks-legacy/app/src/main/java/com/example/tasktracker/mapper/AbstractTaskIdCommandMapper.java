package com.example.tasktracker.mapper;

public abstract class AbstractTaskIdCommandMapper<C> {

    protected abstract C create(Long taskId);

    public C toCommand(Long taskId) {
        return create(taskId);
    }
}
