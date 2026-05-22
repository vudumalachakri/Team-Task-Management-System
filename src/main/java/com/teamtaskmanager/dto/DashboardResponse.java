package com.teamtaskmanager.dto;

import lombok.Builder;
import lombok.Data;
import java.util.Map;

@Data
@Builder
public class DashboardResponse {
    private long totalTasks;
    private Map<String, Long> tasksByStatus;
    private Map<String, Long> tasksByAssignee;
    private long overdueTasks;
}
