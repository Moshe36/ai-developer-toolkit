package com.example.tasktracker.common;

public interface Constants {

    interface ErrorCodes {
        String VALIDATION_FAILED = "VALIDATION_FAILED";
        String MALFORMED_REQUEST = "MALFORMED_REQUEST";
        String INVALID_PARAMETER = "INVALID_PARAMETER";
        String NOT_FOUND = "NOT_FOUND";
        String EMAIL_TAKEN = "EMAIL_TAKEN";
        String TASK_NOT_ASSIGNED = "TASK_NOT_ASSIGNED";
        String TASK_IN_PROGRESS = "TASK_IN_PROGRESS";
        String TASK_ALREADY_DONE = "TASK_ALREADY_DONE";
        String TASK_NOT_DONE = "TASK_NOT_DONE";
        String WIP_LIMIT_REACHED = "WIP_LIMIT_REACHED";
        String CONFLICT = "CONFLICT";
        String METHOD_NOT_ALLOWED = "METHOD_NOT_ALLOWED";
        String UNSUPPORTED_MEDIA_TYPE = "UNSUPPORTED_MEDIA_TYPE";
        String INTERNAL_ERROR = "INTERNAL_ERROR";
    }

    interface Fields {
        String ID = "id";
        String MEMBER_ID = "memberId";
        String ASSIGNEE_ID = "assigneeId";
        String START = "start";
        String END = "end";
        String UNASSIGNED = "unassigned";
        String OVERDUE = "overdue";
        String EMAIL = "email";
        String NAME = "name";
        String TITLE = "title";
        String DESCRIPTION = "description";
        String DUE_DATE = "dueDate";
        String COMPLETED_AT = "completedAt";
        String PRIORITY = "priority";
        String SORT = "sort";
        String DIRECTION = "direction";
        String SEARCH = "search";
        String CREATED_AT = "createdAt";
        String AUTHOR_ID = "authorId";
        String TEXT = "text";
        String WIP_LIMIT = "wipLimit";
    }

    interface BeanNames {
        String TASK_COUNTS_PROCESSOR = "taskCountsProcessor";
        String TASK_COUNTS_PROCESSOR_V2 = "taskCountsProcessorV2";
        String MEMBER_WORKLOAD_PROCESSOR = "memberWorkloadProcessor";
        String MEMBER_WORKLOAD_PROCESSOR_V2 = "memberWorkloadProcessorV2";
        String TASK_SEARCH_PROCESSOR = "taskSearchProcessor";
        String TASK_SEARCH_PROCESSOR_V2 = "taskSearchProcessorV2";
        String TASK_TITLE_PROCESSOR = "taskTitleProcessor";
        String TASK_PRIORITY_PROCESSOR = "taskPriorityProcessor";
        String TASK_REOPEN_PROCESSOR = "taskReopenProcessor";
        String MEMBER_EMAIL_PROCESSOR = "memberEmailProcessor";
        String MEMBER_NAME_PROCESSOR = "memberNameProcessor";
        String MEMBER_NAME_PROCESSOR_V2 = "memberNameProcessorV2";
        String MEMBER_EMAIL_PROCESSOR_V2 = "memberEmailProcessorV2";
        String MEMBER_LOOKUP_PROCESSOR = "memberLookupProcessor";
        String MEMBER_LOOKUP_PROCESSOR_V2 = "memberLookupProcessorV2";
        String TASK_DUE_DATE_PROCESSOR = "taskDueDateProcessor";
        String TASK_CREATE_PROCESSOR = "taskCreateProcessor";
        String TASK_DESCRIPTION_PROCESSOR = "taskDescriptionProcessor";
        String TASK_CREATE_PROCESSOR_V2 = "taskCreateProcessorV2";
        String TASK_DESCRIPTION_PROCESSOR_V2 = "taskDescriptionProcessorV2";
        String TASK_TEXT_MATCHER = "caseInsensitiveTaskTextMatcher";
        String TASK_TEXT_MATCHER_V2 = "foldingTaskTextMatcherV2";
        String OVERDUE_POLICY = "clockOverduePolicy";
        String OVERDUE_POLICY_V2 = "clockOverduePolicyV2";
        String COMMENT_CREATE_PROCESSOR = "commentCreateProcessor";
        String COMMENT_LIST_PROCESSOR = "commentListProcessor";
        String COMMENT_CREATE_PROCESSOR_V2 = "commentCreateProcessorV2";
        String COMMENT_LIST_PROCESSOR_V2 = "commentListProcessorV2";
        String COMMENT_GATEWAY = "commentFacade";
        String COMMENT_GATEWAY_V2 = "commentFacadeV2";
        String MEMBER_WIP_LIMIT_PROCESSOR = "memberWipLimitProcessor";
        String MEMBER_WIP_LIMIT_PROCESSOR_V2 = "memberWipLimitProcessorV2";
        String COMPLETED_TASKS_PROCESSOR = "completedTasksProcessor";
        String COMPLETED_TASKS_PROCESSOR_V2 = "completedTasksProcessorV2";
        String OVERDUE_BY_MEMBER_PROCESSOR = "overdueByMemberProcessor";
    }

    interface Limits {
        int DEFAULT_DESCRIPTION_MAX_LENGTH = 2000;
        int DESCRIPTION_COLUMN_LENGTH = 10000;
        int DEFAULT_MAX_IN_PROGRESS_PER_MEMBER = 5;
        int MIN_WIP_LIMIT = 1;
        int MAX_WIP_LIMIT = 20;
        int DEFAULT_COMMENT_MAX_LENGTH = 1000;
        int COMMENT_COLUMN_LENGTH = 10000;
        int DEFAULT_REPORT_MAX_RANGE_DAYS = 90;
    }

    interface Priorities {
        String LEGACY = "MEDIUM";
    }

    interface Operations {
        String MEMBER_NAME_CHANGE = "member-name-change";
        String MEMBER_LOOKUP = "member-lookup";
        String MEMBER_WIP_LIMIT_CHANGE = "member-wip-limit-change";
        String TASK_REOPEN = "task-reopen";
        String COMPLETED_TASKS_REPORT = "completed-tasks-report";
        String OVERDUE_BY_MEMBER_REPORT = "overdue-by-member-report";
    }

    interface Routes {
        String TASK_REOPEN = "/tasks/{id}/reopen";
        String COMPLETED_TASKS_REPORT = "/reports/completed-tasks";
        String OVERDUE_BY_MEMBER_REPORT = "/reports/overdue-by-member";
    }

    interface LogMessages {
        String TASK_REOPENED = "Task {} reopened";
    }

    interface Messages {
        String DATE_REQUIRED = "Parameter '%s' is required.";
        String DATE_MALFORMED = "Parameter '%s' must be a date (YYYY-MM-DD).";
        String END_BEFORE_START = "Parameter 'end' must not be before 'start'.";
        String RANGE_TOO_LONG = "The range must not exceed %d days.";
    }

    interface EntityNames {
        String TASK = "Task";
        String MEMBER = "Member";
        String COMMENT = "Comment";
    }
}





