package com.example.tasktracker.web.dto;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * The limit is kept as raw JSON so that a value that is not a whole number is reported as a
 * validation failure on {@code wipLimit} instead of being coerced or rejected as malformed JSON.
 */
public record ChangeWipLimitRequest(JsonNode wipLimit) {
}