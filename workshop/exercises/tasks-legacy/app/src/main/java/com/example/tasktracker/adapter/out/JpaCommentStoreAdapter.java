package com.example.tasktracker.adapter.out;

import java.util.List;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.tasktracker.domain.Comment;
import com.example.tasktracker.domain.NewComment;
import com.example.tasktracker.mapper.CommentEntityMapper;
import com.example.tasktracker.mapper.CommentMapper;
import com.example.tasktracker.port.out.CommentStorePort;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.web.dto.CommentView;

@Component
@Transactional
public class JpaCommentStoreAdapter implements CommentStorePort {

    private final CommentRepository commentRepository;
    private final TaskRepository taskRepository;
    private final MemberRepository memberRepository;
    private final CommentMapper commentMapper;
    private final CommentEntityMapper entityMapper;

    public JpaCommentStoreAdapter(CommentRepository commentRepository, TaskRepository taskRepository,
            MemberRepository memberRepository, CommentMapper commentMapper, CommentEntityMapper entityMapper) {
        this.commentRepository = commentRepository;
        this.taskRepository = taskRepository;
        this.memberRepository = memberRepository;
        this.commentMapper = commentMapper;
        this.entityMapper = entityMapper;
    }

    @Override
    public CommentView save(NewComment newComment) {
        Comment entity = entityMapper.toEntity(newComment, taskRepository.getReferenceById(newComment.taskId()),
                memberRepository.getReferenceById(newComment.authorId()));
        return commentMapper.toView(commentRepository.saveAndFlush(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CommentView> findByTask(Long taskId) {
        return commentRepository.findByTaskIdOrderByCreatedAtAscIdAsc(taskId).stream().map(commentMapper::toView)
                .toList();
    }
}
