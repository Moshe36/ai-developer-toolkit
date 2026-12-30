package com.example.tasktracker.api;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.TaskRepository;

class CommentListApiTest extends AbstractApiTest {

    @Autowired
    private CommentRepository comments;
    @Autowired
    private TaskRepository tasks;
    @Autowired
    private MemberRepository members;

    private void comment(long taskId, long authorId, String text) throws Exception {
        postJson("/tasks/" + taskId + "/comments", "{\"authorId\":" + authorId + ",\"text\":\"" + text + "\"}")
                .andExpect(status().isCreated());
    }

    @Test
    void listsCommentsOldestFirstWithAuthors() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long bob = createMember("Bob", "bob@example.com");
        long taskId = createTask("Docs");
        comment(taskId, ada, "first");
        comment(taskId, bob, "second");
        comment(taskId, ada, "third");
        getJson("/tasks/" + taskId + "/comments")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].text").value("first"))
                .andExpect(jsonPath("$[1].text").value("second"))
                .andExpect(jsonPath("$[1].author.name").value("Bob"))
                .andExpect(jsonPath("$[2].text").value("third"))
                .andExpect(jsonPath("$[0].taskId").value(taskId))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-03T08:51:59.450Z"))
                .andExpect(jsonPath("$[0].length()").value(5));
    }

    @Test
    void orderFollowsWriteTimeBeforeInsertOrder() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        Comment later = stored(taskId, ada, "later", "2026-12-03T10:00:00Z");
        Comment earlier = stored(taskId, ada, "earlier", "2026-12-03T09:00:00Z");
        comments.saveAll(java.util.List.of(later, earlier));
        getJson("/tasks/" + taskId + "/comments")
                .andExpect(jsonPath("$[0].text").value("earlier"))
                .andExpect(jsonPath("$[1].text").value("later"));
    }

    private Comment stored(long taskId, long authorId, String text, String at) {
        Comment comment = new Comment();
        comment.setTask(tasks.findById(taskId).orElseThrow());
        comment.setAuthor(members.findById(authorId).orElseThrow());
        comment.setText(text);
        comment.setCreatedAt(Instant.parse(at));
        return comment;
    }

    @Test
    void onlyTheTasksOwnCommentsAreListed() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long one = createTask("One");
        long two = createTask("Two");
        comment(one, ada, "on one");
        comment(two, ada, "on two");
        getJson("/tasks/" + one + "/comments")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].text").value("on one"));
    }

    @Test
    void taskWithoutCommentsGivesEmptyArray() throws Exception {
        long taskId = createTask("Docs");
        getJson("/tasks/" + taskId + "/comments")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void doneTaskCommentsAreListed() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        putJson("/tasks/" + taskId + "/assignee", "{\"memberId\":" + ada + "}").andExpect(status().isOk());
        putJson("/tasks/" + taskId + "/status", "{\"status\":\"DONE\"}").andExpect(status().isOk());
        comment(taskId, ada, "after done");
        getJson("/tasks/" + taskId + "/comments")
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].text").value("after done"));
    }

    @Test
    void unknownTaskIsNotFound() throws Exception {
        getJson("/tasks/9999/comments")
                .andExpect(status().isNotFound())
                .andExpect(error("NOT_FOUND", null));
    }

    @Test
    void nonNumericTaskIdIsInvalidParameter() throws Exception {
        getJson("/tasks/abc/comments")
                .andExpect(status().isBadRequest())
                .andExpect(error("INVALID_PARAMETER", "id"));
    }

    @Test
    void commentsCannotBeEditedOrDeleted() throws Exception {
        long ada = createMember("Ada", "ada@example.com");
        long taskId = createTask("Docs");
        comment(taskId, ada, "keep");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .delete("/tasks/" + taskId + "/comments")).andExpect(status().isMethodNotAllowed());
        putJson("/tasks/" + taskId + "/comments", "{\"text\":\"x\"}").andExpect(status().isMethodNotAllowed());
        getJson("/tasks/" + taskId + "/comments").andExpect(jsonPath("$.length()").value(1));
    }
}
