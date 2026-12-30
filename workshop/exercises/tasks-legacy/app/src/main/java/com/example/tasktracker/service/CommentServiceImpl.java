package com.example.tasktracker.service;

import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.aspect.ValidatedCommentInput;
import com.example.tasktracker.common.Constants;
import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.event.CommentAddedEvent;
import com.example.tasktracker.event.CommentsListedEvent;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.mapper.CommentMapper;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.CommentView;

@Service
@Transactional
public class CommentServiceImpl extends AbstractBaseEntityServiceImpl<Comment, Long> implements CommentService {

    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final MemberService memberService;
    private final CommentMapper commentMapper;
    private final CommentValidator validator;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public CommentServiceImpl(CommentRepository commentRepository, TaskRepository taskRepository,
            MemberService memberService, CommentMapper commentMapper, CommentValidator validator, Clock clock,
            ApplicationEventPublisher events) {
        super(commentRepository, Constants.EntityNames.COMMENT);
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.memberService = memberService;
        this.commentMapper = commentMapper;
        this.validator = validator;
        this.clock = clock;
        this.events = events;
    }

    @Override
    @ValidatedCommentInput
    public CommentView add(CommentCreateCommand command) {
        validator.validateAuthorId(command.authorId());
        validator.validateText(command.text());
        Task task = taskRepository.findById(command.taskId())
                .orElseThrow(() -> new NotFoundException(Constants.EntityNames.TASK, command.taskId(), null));
        Member author = memberService.requireMember(command.authorId(), Constants.Fields.AUTHOR_ID);
        Comment comment = new Comment();
        comment.setTask(task);
        comment.setAuthor(author);
        comment.setText(command.text());
        comment.setCreatedAt(clock.instant().truncatedTo(ChronoUnit.MILLIS));
        Comment saved = persist(comment);
        events.publishEvent(new CommentAddedEvent(saved.getId(), task.getId(), author.getId()));
        return commentMapper.toView(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentView> list(CommentListQuery query) {
        Long taskId = query.taskId();
        if (!taskRepository.existsById(taskId)) {
            throw new NotFoundException(Constants.EntityNames.TASK, taskId, null);
        }
        List<CommentView> views = commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId).stream()
                .map(commentMapper::toView).toList();
        events.publishEvent(new CommentsListedEvent(taskId, views.size()));
        return views;
    }
}
