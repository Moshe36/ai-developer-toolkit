package com.example.library.service.update;

public interface BookUpdateStep {

    BookUpdateCommand apply(BookUpdateCommand command);
}
