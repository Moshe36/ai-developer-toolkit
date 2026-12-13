package com.example.tasktracker.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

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
class TaskDueDateLifecycleIntegrationTest {

    private static final Instant FIRST = Instant.parse("2026-12-31T17:00:00Z");
    private static final Instant SECOND = Instant.parse("2027-01-15T09:30:00Z");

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
    void dueDateIsPersistedChangedRemovedAndFrozenWhenDone() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView created = taskService.create("Docs", null, FIRST);
        assertThat(taskRepository.findById(created.id()).orElseThrow().getDueDate()).isEqualTo(FIRST);

        assertThat(taskService.changeDueDate(created.id(), SECOND).dueDate()).isEqualTo(SECOND);
        assertThat(taskService.get(created.id()).dueDate()).isEqualTo(SECOND);

        assertThat(taskService.removeDueDate(created.id()).dueDate()).isNull();
        assertThat(taskRepository.findById(created.id()).orElseThrow().getDueDate()).isNull();

        taskService.changeDueDate(created.id(), FIRST);
        taskService.assign(created.id(), member.id());
        taskService.changeStatus(created.id(), TaskStatus.DONE);

        assertThatThrownBy(() -> taskService.changeDueDate(created.id(), SECOND))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThatThrownBy(() -> taskService.removeDueDate(created.id()))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThat(taskService.get(created.id()).dueDate()).isEqualTo(FIRST);
    }

    @Test
    void otherChangesAndFiltersLeaveTheDueDateAlone() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView created = taskService.create("Docs", "details", FIRST);
        taskService.changeTitle(created.id(), "Better docs");
        taskService.changeDescription(created.id(), "more");
        taskService.assign(created.id(), member.id());
        taskService.changeStatus(created.id(), TaskStatus.IN_PROGRESS);

        assertThat(taskService.get(created.id()).dueDate()).isEqualTo(FIRST);
        assertThat(taskService.list(TaskStatus.IN_PROGRESS)).singleElement()
                .extracting(TaskView::dueDate).isEqualTo(FIRST);
    }

    @Test
    void servicesRejectPastDueDatesEvenWithoutTheController() {
        TaskView created = taskService.create("Docs");
        assertThatThrownBy(() -> taskService.create("Late", null, Instant.parse("2026-12-03T08:51:59.449Z")))
                .isInstanceOf(ValidationFailedException.class);
        assertThatThrownBy(() -> taskService.changeDueDate(created.id(), Instant.parse("2020-01-01T00:00:00Z")))
                .isInstanceOf(ValidationFailedException.class);
        assertThat(taskService.list()).hasSize(1);
        assertThat(taskService.get(created.id()).dueDate()).isNull();
    }
}
