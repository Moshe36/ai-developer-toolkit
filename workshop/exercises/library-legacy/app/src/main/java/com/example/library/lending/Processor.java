package com.example.library.lending;

public interface Processor<I, O> {

    O process(I input);
}
