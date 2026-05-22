package com.teamtaskmanager.service;

import com.teamtaskmanager.dto.TaskRequest;
import com.teamtaskmanager.dto.TaskResponse;
import com.teamtaskmanager.entity.*;
import com.teamtaskmanager.exception.BadRequestException;
import com.teamtaskmanager.exception.ResourceNotFoundException;
import com.teamtaskmanager.exception.UnauthorizedException;
import com.teamtaskmanager.repository.ProjectMemberRepository;
import com.teamtaskmanager.repository.ProjectRepository;
import com.teamtaskmanager.repository.TaskRepository;
import com.teamtaskmanager.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TaskService {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectService projectService;

    @Transactional
    public TaskResponse createTask(Long projectId, TaskRequest request, User currentUser) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found with id: " + projectId));

        projectService.verifyAdminAccess(projectId, currentUser.getId());

        User assignee = null;
        if (request.getAssigneeId() != null) {
            assignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assignee not found with id: " + request.getAssigneeId()));
            
            if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assignee.getId())) {
                throw new BadRequestException("Assignee must be a member of the project");
            }
        }

        TaskStatus status = request.getStatus() != null ? request.getStatus() : TaskStatus.TO_DO;

        Task task = Task.builder()
                .project(project)
                .title(request.getTitle())
                .description(request.getDescription())
                .dueDate(request.getDueDate())
                .priority(request.getPriority())
                .status(status)
                .assignee(assignee)
                .creator(currentUser)
                .build();

        Task savedTask = taskRepository.save(task);
        return mapToTaskResponse(savedTask);
    }

    public List<TaskResponse> getProjectTasks(Long projectId, User currentUser) {
        projectService.verifyMemberAccess(projectId, currentUser.getId());

        List<Task> tasks;
        
        ProjectRole role = projectService.getProjectRoleForUser(projectId, currentUser.getId());
        if (role == ProjectRole.MEMBER) {
            tasks = taskRepository.findByProjectIdAndAssigneeId(projectId, currentUser.getId());
        } else {
            tasks = taskRepository.findByProjectId(projectId);
        }

        return tasks.stream().map(this::mapToTaskResponse).collect(Collectors.toList());
    }

    @Transactional
    public TaskResponse updateTask(Long projectId, Long taskId, TaskRequest request, User currentUser) {
        Task task = getTaskAndVerifyProject(projectId, taskId);

        projectService.verifyAdminAccess(projectId, currentUser.getId());

        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setDueDate(request.getDueDate());
        task.setPriority(request.getPriority());

        if (request.getStatus() != null) {
            task.setStatus(request.getStatus());
        }

        if (request.getAssigneeId() != null) {
            User assignee = userRepository.findById(request.getAssigneeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Assignee not found with id: " + request.getAssigneeId()));
            if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assignee.getId())) {
                throw new BadRequestException("Assignee must be a member of the project");
            }
            task.setAssignee(assignee);
        } else {
            task.setAssignee(null);
        }

        Task updatedTask = taskRepository.save(task);
        return mapToTaskResponse(updatedTask);
    }

    @Transactional
    public TaskResponse assignTask(Long projectId, Long taskId, Long assigneeId, User currentUser) {
        Task task = getTaskAndVerifyProject(projectId, taskId);

        projectService.verifyAdminAccess(projectId, currentUser.getId());

        User assignee = userRepository.findById(assigneeId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignee not found with id: " + assigneeId));

        if (!projectMemberRepository.existsByProjectIdAndUserId(projectId, assigneeId)) {
            throw new BadRequestException("Assignee must be a member of the project");
        }

        task.setAssignee(assignee);
        Task updatedTask = taskRepository.save(task);
        return mapToTaskResponse(updatedTask);
    }

    @Transactional
    public TaskResponse updateTaskStatus(Long projectId, Long taskId, TaskStatus status, User currentUser) {
        Task task = getTaskAndVerifyProject(projectId, taskId);

        ProjectRole role = projectService.getProjectRoleForUser(projectId, currentUser.getId());
        if (role == null) {
            throw new UnauthorizedException("You are not associated with this project");
        }

        if (role == ProjectRole.MEMBER) {
            if (task.getAssignee() == null || !task.getAssignee().getId().equals(currentUser.getId())) {
                throw new UnauthorizedException("You can only update the status of tasks assigned to you");
            }
        }

        task.setStatus(status);
        Task updatedTask = taskRepository.save(task);
        return mapToTaskResponse(updatedTask);
    }

    @Transactional
    public void deleteTask(Long projectId, Long taskId, User currentUser) {
        Task task = getTaskAndVerifyProject(projectId, taskId);

        projectService.verifyAdminAccess(projectId, currentUser.getId());

        taskRepository.delete(task);
    }

    private Task getTaskAndVerifyProject(Long projectId, Long taskId) {
        Task task = taskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found with id: " + taskId));

        if (!task.getProject().getId().equals(projectId)) {
            throw new BadRequestException("Task does not belong to the specified project");
        }

        return task;
    }

    private TaskResponse mapToTaskResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .projectId(task.getProject().getId())
                .title(task.getTitle())
                .description(task.getDescription())
                .dueDate(task.getDueDate())
                .priority(task.getPriority())
                .status(task.getStatus())
                .assigneeId(task.getAssignee() != null ? task.getAssignee().getId() : null)
                .assigneeName(task.getAssignee() != null ? task.getAssignee().getName() : null)
                .assigneeEmail(task.getAssignee() != null ? task.getAssignee().getEmail() : null)
                .creatorId(task.getCreator().getId())
                .creatorName(task.getCreator().getName())
                .createdAt(task.getCreatedAt())
                .build();
    }
}
