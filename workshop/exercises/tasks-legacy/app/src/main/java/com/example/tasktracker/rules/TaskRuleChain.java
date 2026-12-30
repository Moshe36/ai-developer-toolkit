package com.example.tasktracker.rules;

import java.util.List;

import org.springframework.stereotype.Component;

import com.example.tasktracker.domain.Member;
import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

@Component
public class TaskRuleChain {

    private final List<TaskChangeRule> rules;

    public TaskRuleChain(List<TaskChangeRule> rules) {
        this.rules = List.copyOf(rules);
    }

    public void checkStatusChange(Task task, TaskStatus target) {
        rules.forEach(rule -> rule.checkStatusChange(task, target));
    }

    public void checkAssignment(Task task) {
        rules.forEach(rule -> rule.checkAssignment(task));
    }

    public void checkReassignment(Task task, Member newAssignee) {
        rules.forEach(rule -> rule.checkReassignment(task, newAssignee));
    }

    public void checkUnassignment(Task task) {
        rules.forEach(rule -> rule.checkUnassignment(task));
    }

    public void checkReopen(Task task) {
        rules.forEach(rule -> rule.checkReopen(task));
    }

    public void checkTitleChange(Task task) {
        rules.forEach(rule -> rule.checkTitleChange(task));
    }

    public void checkDueDateChange(Task task) {
        rules.forEach(rule -> rule.checkDueDateChange(task));
    }

    public void checkPriorityChange(Task task) {
        rules.forEach(rule -> rule.checkPriorityChange(task));
    }

    public void checkDescriptionChange(Task task) {
        rules.forEach(rule -> rule.checkDescriptionChange(task));
    }
}
