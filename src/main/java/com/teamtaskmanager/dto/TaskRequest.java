package com.teamtaskmanager.dto;

import com.teamtaskmanager.entity.TaskPriority;
import com.teamtaskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDate;

@Data
public class TaskRequest {
    @NotBlank(message = "Title is required")
    private String title;

    private String description;

    private LocalDate dueDate;

    @NotNull(message = "Priority is required")
    private TaskPriority priority;

    private TaskStatus status;

    private Long assigneeId;
}
