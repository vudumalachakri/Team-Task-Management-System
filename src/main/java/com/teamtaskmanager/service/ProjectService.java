package com.teamtaskmanager.service;

import com.teamtaskmanager.dto.MemberRequest;
import com.teamtaskmanager.dto.MemberResponse;
import com.teamtaskmanager.dto.ProjectRequest;
import com.teamtaskmanager.dto.ProjectResponse;
import com.teamtaskmanager.entity.Project;
import com.teamtaskmanager.entity.ProjectMember;
import com.teamtaskmanager.entity.ProjectRole;
import com.teamtaskmanager.entity.User;
import com.teamtaskmanager.exception.BadRequestException;
import com.teamtaskmanager.exception.ResourceNotFoundException;
import com.teamtaskmanager.exception.UnauthorizedException;
import com.teamtaskmanager.repository.ProjectMemberRepository;
import com.teamtaskmanager.repository.ProjectRepository;
import com.teamtaskmanager.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProjectService {

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Transactional
    public ProjectResponse createProject(ProjectRequest request, User currentUser) {
        Project project = Project.builder()
                .name(request.getName())
                .description(request.getDescription())
                .creator(currentUser)
                .build();

        Project savedProject = projectRepository.save(project);

        ProjectMember member = ProjectMember.builder()
                .project(savedProject)
                .user(currentUser)
                .role(ProjectRole.ADMIN)
                .build();
        projectMemberRepository.save(member);

        return mapToProjectResponse(savedProject, ProjectRole.ADMIN.name());
    }

    public List<ProjectResponse> getProjects(User currentUser) {
        List<Project> projects = projectRepository.findAllByUserId(currentUser.getId());
        return projects.stream().map(project -> {
            ProjectRole role = getProjectRoleForUser(project.getId(), currentUser.getId());
            return mapToProjectResponse(project, role != null ? role.name() : null);
        }).collect(Collectors.toList());
    }

    public ProjectResponse getProjectById(Long id, User currentUser) {
        Project project = projectRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + id));

        ProjectRole role = getProjectRoleForUser(id, currentUser.getId());
        if (role == null) {
            throw new UnauthorizedException("You are not a member of this project");
        }

        return mapToProjectResponse(project, role.name());
    }

    @Transactional
    public MemberResponse addMember(Long projectId, MemberRequest request, User currentUser) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        verifyAdminAccess(projectId, currentUser.getId());

        User memberUser = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + request.getEmail()));

        if (projectMemberRepository.existsByProjectIdAndUserId(projectId, memberUser.getId())) {
            throw new BadRequestException("User is already a member of this project");
        }

        ProjectMember projectMember = ProjectMember.builder()
                .project(project)
                .user(memberUser)
                .role(request.getRole())
                .build();

        ProjectMember saved = projectMemberRepository.save(projectMember);

        return MemberResponse.builder()
                .userId(saved.getUser().getId())
                .name(saved.getUser().getName())
                .email(saved.getUser().getEmail())
                .role(saved.getRole())
                .build();
    }

    @Transactional
    public void removeMember(Long projectId, Long userId, User currentUser) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        verifyAdminAccess(projectId, currentUser.getId());

        if (project.getCreator().getId().equals(userId)) {
            throw new BadRequestException("Cannot remove the project creator/owner");
        }

        ProjectMember projectMember = projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("User is not a member of this project"));

        projectMemberRepository.delete(projectMember);
    }

    public List<MemberResponse> getMembers(Long projectId, User currentUser) {
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, currentUser.getId())) {
            throw new UnauthorizedException("You are not a member of this project");
        }

        List<ProjectMember> members = projectMemberRepository.findByProjectId(projectId);
        return members.stream().map(pm -> MemberResponse.builder()
                .userId(pm.getUser().getId())
                .name(pm.getUser().getName())
                .email(pm.getUser().getEmail())
                .role(pm.getRole())
                .build()
        ).collect(Collectors.toList());
    }

    public ProjectRole getProjectRoleForUser(Long projectId, Long userId) {
        return projectMemberRepository.findByProjectIdAndUserId(projectId, userId)
                .map(ProjectMember::getRole)
                .orElse(null);
    }

    public void verifyAdminAccess(Long projectId, Long userId) {
        ProjectRole role = getProjectRoleForUser(projectId, userId);
        if (role != ProjectRole.ADMIN) {
            throw new UnauthorizedException("Only project Admins are allowed to perform this action");
        }
    }

    public void verifyMemberAccess(Long projectId, Long userId) {
        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, userId)) {
            throw new UnauthorizedException("You are not a member of this project");
        }
    }

    private ProjectResponse mapToProjectResponse(Project project, String role) {
        return ProjectResponse.builder()
                .id(project.getId())
                .name(project.getName())
                .description(project.getDescription())
                .creatorId(project.getCreator().getId())
                .creatorName(project.getCreator().getName())
                .createdAt(project.getCreatedAt())
                .currentUserRole(role)
                .build();
    }
}
