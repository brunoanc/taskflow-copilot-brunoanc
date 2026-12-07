package com.taskflow.dto;

import com.taskflow.model.TaskStatus;

import java.util.Map;

public record ProjectSummaryResponse(
        Long projectId,
        String projectName,
        long totalTasks,
        Map<TaskStatus, Long> byStatus,
        long overdue
) {
}
