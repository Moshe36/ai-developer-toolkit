package com.example.tasktracker.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.example.tasktracker.web.dto.AddCommentRequest;
import com.example.tasktracker.web.dto.CommentView;

import jakarta.validation.Valid;

@RestController
public class CommentController {

    private final CommentGateway commentFacade;

    public CommentController(CommentGateway commentFacade) {
        this.commentFacade = commentFacade;
    }

    @GetMapping("/tasks/{id}/comments")
    public List<CommentView> listComments(@PathVariable Long id) {
        return commentFacade.listComments(id);
    }

    @PostMapping("/tasks/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public CommentView addComment(@PathVariable Long id, @Valid @RequestBody AddCommentRequest request) {
        return commentFacade.addComment(id, request);
    }
}
