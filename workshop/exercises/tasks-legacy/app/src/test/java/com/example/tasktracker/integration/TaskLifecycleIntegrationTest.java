package com.example.tasktracker.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import com.example.tasktracker.domain.TaskStatus;
import com.example.tasktracker.exception.EmailTakenException;
import com.example.tasktracker.exception.NotFoundException;
import com.example.tasktracker.exception.TaskAlreadyDoneException;
import com.example.tasktracker.repository.MemberRepository;
import com.example.tasktracker.repository.CommentRepository;
import com.example.tasktracker.repository.TaskRepository;
import com.example.tasktracker.service.MemberService;
import com.example.tasktracker.service.TaskFilter;
import com.example.tasktracker.service.TaskService;
import com.example.tasktracker.support.FixedClockTestConfig;
import com.example.tasktracker.web.dto.CreateMemberRequest;
import com.example.tasktracker.web.dto.TaskView;

@SpringBootTest
@Import(FixedClockTestConfig.class)
class TaskLifecycleIntegrationTest {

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
    @Autowired
    private Clock clock;

    @BeforeEach
    void clean() {
        commentRepository.deleteAll();
        taskRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void titleChangePersistsUntilTaskIsDone() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView task = taskService.create("Wrtie docs");
        taskService.assign(task.id(), member.id());
        TaskView renamed = taskService.changeTitle(task.id(), "Write docs");

        assertThat(renamed.title()).isEqualTo("Write docs");
        assertThat(renamed.status()).isEqualTo(TaskStatus.TODO);
        assertThat(taskService.get(task.id()).title()).isEqualTo("Write docs");
        assertThat(taskService.get(task.id()).assignee().id()).isEqualTo(member.id());

        taskService.changeStatus(task.id(), TaskStatus.DONE);
        assertThatThrownBy(() -> taskService.changeTitle(task.id(), "Other"))
                .isInstanceOf(TaskAlreadyDoneException.class);
        assertThat(taskService.get(task.id()).title()).isEqualTo("Write docs");
    }

    @Test
    void clockBeanIsOverridable() {
        assertThat(clock.instant()).isEqualTo(FixedClockTestConfig.NOW);
    }

    @Test
    void fullLifecyclePersistsState() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView task = taskService.create("Docs");
        taskService.assign(task.id(), member.id());
        taskService.changeStatus(task.id(), TaskStatus.IN_PROGRESS);
        TaskView done = taskService.changeStatus(task.id(), TaskStatus.DONE);

        assertThat(done.createdAt()).isEqualTo(FixedClockTestConfig.NOW);
        assertThat(taskService.get(task.id()).assignee().id()).isEqualTo(member.id());
        assertThatThrownBy(() -> taskService.changeStatus(task.id(), TaskStatus.TODO))
                .isInstanceOf(TaskAlreadyDoneException.class);
    }

    @Test
    void statusFilterReflectsPersistedStateInIdOrder() {
        var member = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        TaskView first = taskService.create("First");
        TaskView second = taskService.create("Second");
        TaskView third = taskService.create("Third");
        taskService.assign(first.id(), member.id());
        taskService.changeStatus(first.id(), TaskStatus.DONE);
        taskService.assign(third.id(), member.id());
        taskService.changeStatus(third.id(), TaskStatus.DONE);

        assertThat(taskService.list(TaskStatus.DONE)).extracting(TaskView::id)
                .containsExactly(first.id(), third.id());
        assertThat(taskService.list(TaskStatus.TODO)).extracting(TaskView::id).containsExactly(second.id());
        assertThat(taskService.list(TaskStatus.IN_PROGRESS)).isEmpty();
        assertThat(taskService.list(null)).hasSize(3);
        assertThat(taskService.list()).hasSize(3);
    }

    @Test
    void emailUniquenessIsCaseInsensitive() {
        memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        assertThatThrownBy(() -> memberService.create(new CreateMemberRequest("Ada 2", "ADA@EXAMPLE.COM")))
                .isInstanceOf(EmailTakenException.class);
        assertThat(memberService.list()).hasSize(1);
    }

    @Test
    void assigneeFilterReflectsPersistedStateAndReassignment() {
        var ada = memberService.create(new CreateMemberRequest("Ada", "ada@example.com"));
        var bob = memberService.create(new CreateMemberRequest("Bob", "bob@example.com"));
        TaskView first = taskService.create("First");
        TaskView second = taskService.create("Second");
        taskService.create("Unassigned");
        taskService.assign(first.id(), ada.id());
        taskService.assign(second.id(), ada.id());
        taskService.changeStatus(second.id(), TaskStatus.DONE);

        assertThat(taskService.search(TaskFilter.builder().assigneeId(ada.id()).build()))
                .extracting(TaskView::id).containsExactly(first.id(), second.id());
        assertThat(taskService.search(TaskFilter.builder().assigneeId(ada.id()).status(TaskStatus.DONE).build()))
                .extracting(TaskView::id).containsExactly(second.id());
        assertThat(taskService.search(TaskFilter.builder().assigneeId(bob.id()).build())).isEmpty();

        taskService.assign(first.id(), bob.id());
        assertThat(taskService.search(TaskFilter.builder().assigneeId(ada.id()).build()))
                .extracting(TaskView::id).containsExactly(second.id());
        assertThat(taskService.search(TaskFilter.builder().assigneeId(bob.id()).build()))
                .extracting(TaskView::id).containsExactly(first.id());
        assertThat(taskService.search(TaskFilter.builder().build())).hasSize(3);
    }

    @Test
    void assigneeFilterForUnknownMemberIsNotFound() {
        assertThatThrownBy(() -> taskService.search(TaskFilter.builder().assigneeId(999L).build()))
                .isInstanceOfSatisfying(NotFoundException.class,
                        e -> assertThat(e.getField()).isEqualTo("assigneeId"));
    }
}