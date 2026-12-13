package com.example.tasktracker.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByStatus(TaskStatus status, Sort sort);

    List<Task> findByAssigneeId(Long assigneeId, Sort sort);

    List<Task> findByAssigneeIsNull(Sort sort);

    List<Task> findByAssigneeIsNullAndStatus(TaskStatus status, Sort sort);

    List<Task> findByAssigneeIdAndStatus(Long assigneeId, TaskStatus status, Sort sort);

    @Query("select t from Task t where t.status = :status and t.completedAt >= :from and t.completedAt < :to "
            + "order by t.id")
    List<Task> findCompletedBetween(@Param("status") TaskStatus status, @Param("from") Instant from,
            @Param("to") Instant to);

    List<Task> findByStatusAndAssigneeIdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(TaskStatus status,
            Long assigneeId, Instant from, Instant to);

    List<Task> findByDueDateIsNotNull();

    long countByAssigneeIdAndStatus(Long assigneeId, TaskStatus status);

    @Query("select t.assignee.id as memberId, t.status as status, count(t) as total "
            + "from Task t where t.assignee is not null group by t.assignee.id, t.status")
    List<MemberStatusCount> countByAssigneeAndStatus();
}