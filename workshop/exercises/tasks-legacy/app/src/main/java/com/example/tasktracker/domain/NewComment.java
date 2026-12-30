package com.example.tasktracker.domain;

import java.time.Instant;

public record NewComment(Long taskId, Long authorId, String text, Instant createdAt) {

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {

        private Long taskId;
        private Long authorId;
        private String text;
        private Instant createdAt;

        public Builder taskId(Long taskId) {
            this.taskId = taskId;
            return this;
        }

        public Builder authorId(Long authorId) {
            this.authorId = authorId;
            return this;
        }

        public Builder text(String text) {
            this.text = text;
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            this.createdAt = createdAt;
            return this;
        }

        public NewComment build() {
            return new NewComment(taskId, authorId, text, createdAt);
        }
    }
}
