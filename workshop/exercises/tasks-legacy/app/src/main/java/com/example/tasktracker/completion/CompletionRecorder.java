package com.example.tasktracker.completion;

import com.example.tasktracker.domain.Task;
import com.example.tasktracker.domain.TaskStatus;

public interface CompletionRecorder {

    /**
     * Records the completion time on the task when the target status completes it.
     *
     * @return true when a completion time was recorded by this call
     */
    boolean record(Task task, TaskStatus target);

    /**
     * Clears the completion time of a task that is being reopened.
     *
     * @return true when a completion time was present and has been cleared
     */
    boolean clear(Task task);
}
