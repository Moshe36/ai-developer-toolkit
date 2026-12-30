package com.example.tasktracker.port.in;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.mapper.NewCommentFactory;
import com.example.tasktracker.port.out.CommentAuthorPort;
import com.example.tasktracker.port.out.CommentEventPort;
import com.example.tasktracker.port.out.CommentStorePort;
import com.example.tasktracker.port.out.CommentTaskPort;
import com.example.tasktracker.rules.CommentRuleChain;
import com.example.tasktracker.service.CommentCreateCommand;
import com.example.tasktracker.web.dto.CommentView;

@Service
@Transactional
public class AddCommentService implements AddCommentUseCase {

    private final CommentRuleChain rules;
    private final CommentTaskPort tasks;
    private final CommentAuthorPort authors;
    private final CommentStorePort store;
    private final CommentEventPort events;
    private final NewCommentFactory draftFactory;

    public AddCommentService(CommentRuleChain rules, CommentTaskPort tasks, CommentAuthorPort authors,
            CommentStorePort store, CommentEventPort events, NewCommentFactory draftFactory) {
        this.rules = rules;
        this.tasks = tasks;
        this.authors = authors;
        this.store = store;
        this.events = events;
        this.draftFactory = draftFactory;
    }

    @Override
    public CommentView addComment(CommentCreateCommand command) {
        rules.check(command);
        tasks.requireTask(command.taskId());
        authors.requireAuthor(command.authorId());
        NewComment draft = draftFactory.fromCommand(command);
        CommentView view = store.save(draft);
        events.commentAdded(view.id(), command.taskId(), command.authorId());
        return view;
    }
}
