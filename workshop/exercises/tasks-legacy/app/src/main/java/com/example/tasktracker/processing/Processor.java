package com.example.tasktracker.processing;

public interface Processor<I, O> {

    O process(I input);
}
