package com.teamtaskmanager.dto;

import lombok.Builder;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Builder
public class ProjectResponse {
    private Long id;
    private String name;
    private String description;
    private Long creatorId;
    private String creatorName;
    private LocalDateTime createdAt;
    private String currentUserRole;
}
