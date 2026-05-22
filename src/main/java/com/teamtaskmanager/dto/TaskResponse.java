package com.teamtaskmanager.dto;

import com.teamtaskmanager.entity.TaskPriority;
import com.teamtaskmanager.entity.TaskStatus;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class TaskResponse {
    private Long id;
    private Long projectId;
    private String title;
    private String description;
    private LocalDate dueDate;
    private TaskPriority priority;
    private TaskStatus status;
    private Long assigneeId;
    private String assigneeName;
    private String assigneeEmail;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createdAt;
}
