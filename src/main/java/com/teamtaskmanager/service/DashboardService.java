package com.teamtaskmanager.service;

import com.teamtaskmanager.dto.DashboardResponse;
import com.teamtaskmanager.entity.Task;
import com.teamtaskmanager.entity.TaskStatus;
import com.teamtaskmanager.entity.User;
import com.teamtaskmanager.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private ProjectService projectService;

    public DashboardResponse getDashboardData(Long projectId, User currentUser) {
        projectService.verifyMemberAccess(projectId, currentUser.getId());

        List<Task> tasks = taskRepository.findByProjectId(projectId);

        long totalTasks = tasks.size();

        Map<String, Long> tasksByStatus = tasks.stream()
                .collect(Collectors.groupingBy(t -> t.getStatus().name(), Collectors.counting()));
        
        for (TaskStatus status : TaskStatus.values()) {
            tasksByStatus.putIfAbsent(status.name(), 0L);
        }

        Map<String, Long> tasksByAssignee = new HashMap<>();
        for (Task task : tasks) {
            String assigneeName = task.getAssignee() != null ? task.getAssignee().getName() : "Unassigned";
            tasksByAssignee.put(assigneeName, tasksByAssignee.getOrDefault(assigneeName, 0L) + 1);
        }

        LocalDate today = LocalDate.now();
        long overdueTasks = tasks.stream()
                .filter(t -> t.getDueDate() != null 
                        && t.getDueDate().isBefore(today) 
                        && t.getStatus() != TaskStatus.DONE)
                .count();

        return DashboardResponse.builder()
                .totalTasks(totalTasks)
                .tasksByStatus(tasksByStatus)
                .tasksByAssignee(tasksByAssignee)
                .overdueTasks(overdueTasks)
                .build();
    }
}
