package com.example.tasktracker.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.exception.ValidationFailedException;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.support.FixedClockTestConfig;
import com.example.tasktracker.web.dto.CreateMemberRequest;
import com.example.tasktracker.web.dto.TaskView;

@SpringBootTest
@Import(FixedClockTestConfig.class)
class TaskDescriptionLifecycleIntegrationTest {

    @Autowired
    private TaskService taskService;
    @Autowired
    private MemberService memberService;
    @Autowired
    private TaskRepository taskRepository;
    @Autowired
    private CommentRepository commentRepository;
    @Autowired
    private MemberRepository memberRepository;

    @BeforeEach
    void clean() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void descriptionIsPersistedEditedClearedAndFrozenWhenDone() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView created = taskService.create("Docs", "first");
        assertThat(taskRepository.findById(created.id()).orElseThrow().getDescription()).isEqualTo("first");

        assertThat(taskService.changeDescription(created.id(), "second").description()).isEqualTo("second");
        assertThat(taskService.get(created.id()).description()).isEqualTo("second");

        assertThat(taskService.changeDescription(created.id(), "").description()).isNull();
        assertThat(taskRepository.findById(created.id()).orElseThrow().getDescription()).isNull();

        taskService.changeDescription(created.id(), "keep me");
        taskService.assign(created.id(), member.id());
        taskService.changeStatus(created.id(), TaskStatus.DONE);

        assertThatThrownBy(() -> taskService.changeDescription(created.id(), "changed"))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThatThrownBy(() -> taskService.changeDescription(created.id(), null))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThat(taskService.get(created.id()).description()).isEqualTo("keep me");
    }

    @Test
    void descriptionSurvivesOtherChangesAndShowsInLists() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView created = taskService.create("Docs", "details");
        taskService.changeTitle(created.id(), "Write docs");
        taskService.assign(created.id(), member.id());
        taskService.changeStatus(created.id(), TaskStatus.IN_PROGRESS);

        Task stored = taskRepository.findById(created.id()).orElseThrow();
        assertThat(stored.getDescription()).isEqualTo("details");
        assertThat(taskService.list(TaskStatus.IN_PROGRESS)).extracting(TaskView::description)
                .containsExactly("details");
    }

    @Test
    void tooLongDescriptionIsRejectedOnCreateAndNothingIsStored() {
        assertThatThrownBy(() -> taskService.create("Docs", "x".repeat(2001)))
                .isInstanceOf(ValidationFailedException.class);
        assertThat(taskRepository.count()).isZero();
    }
}