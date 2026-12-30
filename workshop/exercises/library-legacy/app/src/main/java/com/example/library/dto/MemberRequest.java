package com.example.library.dto;

import com.example.library.validation.ValidExpiresAt;
import com.example.library.validation.ValidMemberType;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * {@code type} is kept as text so that an unknown value is a validation error; missing means {@code STANDARD}.
 * {@code expiresAt} is kept as text for the same reason; missing means the default expiry on create and the
 * current one on edit.
 */
public record MemberRequest(
        @NotBlank(message = "must not be blank") String name,
        @NotBlank(message = "must not be blank") @Email(message = "must be a valid email address") String email,
        @ValidMemberType String type,
        @ValidExpiresAt String expiresAt) {
}
