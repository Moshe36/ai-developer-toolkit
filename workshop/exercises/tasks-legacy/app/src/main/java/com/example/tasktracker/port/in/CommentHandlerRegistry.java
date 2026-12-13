package com.example.tasktracker.port.in;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Component;

@Component
public class CommentHandlerRegistry {

    private final Map<Class<?>, CommentHandler<?, ?>> handlers = new HashMap<>();

    public CommentHandlerRegistry(List<CommentHandler<?, ?>> registered) {
        for (CommentHandler<?, ?> handler : registered) {
            if (handlers.put(handler.inputType(), handler) != null) {
                throw new IllegalStateException("Duplicate comment handler for " + handler.inputType().getName());
            }
        }
    }

    @SuppressWarnings("unchecked")
    public <I, O> O dispatch(I input) {
        CommentHandler<I, O> handler = (CommentHandler<I, O>) handlers.get(input.getClass());
        if (handler == null) {
            throw new IllegalArgumentException("No comment handler for " + input.getClass().getName());
        }
        return handler.handle(input);
    }
}
