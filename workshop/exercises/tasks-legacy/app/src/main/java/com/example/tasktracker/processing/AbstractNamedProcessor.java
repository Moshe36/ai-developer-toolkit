package com.example.tasktracker.processing;

public abstract class AbstractNamedProcessor<I, O> implements Processor<I, O> {

    private final String operation;

    protected AbstractNamedProcessor(String operation) {
        this.operation = operation;
    }

    public String operation() {
        return operation;
    }

    @Override
    public O process(I input) {
        return execute(input);
    }

    protected abstract O execute(I input);
}
