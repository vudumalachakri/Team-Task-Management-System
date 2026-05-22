package com.teamtaskmanager.dto;

import com.teamtaskmanager.entity.ProjectRole;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MemberResponse {
    private Long userId;
    private String name;
    private String email;
    private ProjectRole role;
}
