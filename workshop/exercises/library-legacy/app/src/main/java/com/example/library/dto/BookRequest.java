package com.example.library.dto;

import com.example.library.validation.ValidIsbn;
import com.example.library.validation.ValidPublicationYear;

import jakarta.validation.constraints.NotBlank;

public record BookRequest(
        @NotBlank(message = "must not be blank") String title,
        @NotBlank(message = "must not be blank") String author,
        @ValidIsbn String isbn,
        @ValidPublicationYear Integer publicationYear) {
}
