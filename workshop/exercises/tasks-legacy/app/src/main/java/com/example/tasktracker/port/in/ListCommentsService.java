package com.example.tasktracker.port.in;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.port.out.CommentEventPort;
import com.example.tasktracker.port.out.CommentStorePort;
import com.example.tasktracker.port.out.CommentTaskPort;
import com.example.tasktracker.service.CommentListQuery;
import com.example.tasktracker.web.dto.CommentView;

@Service
@Transactional(readOnly = true)
public class ListCommentsService implements ListCommentsUseCase {

    private final CommentTaskPort tasks;
    private final CommentStorePort store;
    private final CommentEventPort events;

    public ListCommentsService(CommentTaskPort tasks, CommentStorePort store, CommentEventPort events) {
        this.tasks = tasks;
        this.store = store;
        this.events = events;
    }

    @Override
    public List<CommentView> listComments(CommentListQuery query) {
        tasks.requireTask(query.taskId());
        List<CommentView> views = store.findByTask(query.taskId());
        events.commentsListed(query.taskId(), views.size());
        return views;
    }
}
