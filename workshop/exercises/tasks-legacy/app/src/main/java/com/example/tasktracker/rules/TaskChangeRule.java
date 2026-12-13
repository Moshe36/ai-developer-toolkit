package com.example.tasktracker.rules;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

public interface TaskChangeRule {

    void checkStatusChange(Task task, TaskStatus target);

    void checkAssignment(Task task);

    default void checkReassignment(Task task, Member newAssignee) {
        // rules that do not depend on who receives the task keep this default
    }

    default void checkUnassignment(Task task) {
        // rules that do not restrict unassigning keep this default
    }

    default void checkReopen(Task task) {
        // rules that do not restrict reopening keep this default
    }

    default void checkTitleChange(Task task) {
        // rules that do not restrict retitling keep this default
    }

    default void checkDueDateChange(Task task) {
        // rules that do not restrict changing the due date keep this default
    }

    default void checkPriorityChange(Task task) {
        // rules that do not restrict changing the priority keep this default
    }

    default void checkDescriptionChange(Task task) {
        // rules that do not restrict editing the description keep this default
    }
}
