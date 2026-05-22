package com.teamtaskmanager.controller;

import com.teamtaskmanager.config.JwtTokenProvider;
import com.teamtaskmanager.entity.*;
import com.teamtaskmanager.repository.ProjectMemberRepository;
import com.teamtaskmanager.repository.ProjectRepository;
import com.teamtaskmanager.repository.TaskRepository;
import com.teamtaskmanager.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class DashboardControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository projectMemberRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private User adminUser;
    private User memberUser;
    private String adminToken;
    private Project project;

    @BeforeEach
    public void setup() {
        taskRepository.deleteAll();
        projectMemberRepository.deleteAll();
        projectRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = User.builder()
                .name("Admin User")
                .email("admin@example.com")
                .password(passwordEncoder.encode("password123"))
                .build();
        adminUser = userRepository.save(adminUser);
        adminToken = "Bearer " + tokenProvider.generateToken(adminUser.getEmail());

        memberUser = User.builder()
                .name("Member User")
                .email("member@example.com")
                .password(passwordEncoder.encode("password123"))
                .build();
        memberUser = userRepository.save(memberUser);

        project = Project.builder()
                .name("Test Project")
                .creator(adminUser)
                .build();
        project = projectRepository.save(project);

        projectMemberRepository.save(ProjectMember.builder()
                .project(project)
                .user(adminUser)
                .role(ProjectRole.ADMIN)
                .build());

        projectMemberRepository.save(ProjectMember.builder()
                .project(project)
                .user(memberUser)
                .role(ProjectRole.MEMBER)
                .build());

        // Create tasks
        taskRepository.save(Task.builder()
                .project(project)
                .title("Task 1")
                .priority(TaskPriority.HIGH)
                .status(TaskStatus.TO_DO)
                .dueDate(LocalDate.now().plusDays(1))
                .creator(adminUser)
                .assignee(memberUser)
                .build());

        taskRepository.save(Task.builder()
                .project(project)
                .title("Task 2")
                .priority(TaskPriority.MEDIUM)
                .status(TaskStatus.IN_PROGRESS)
                .dueDate(LocalDate.now().minusDays(1)) // overdue
                .creator(adminUser)
                .assignee(memberUser)
                .build());

        taskRepository.save(Task.builder()
                .project(project)
                .title("Task 3")
                .priority(TaskPriority.LOW)
                .status(TaskStatus.DONE)
                .dueDate(LocalDate.now().minusDays(2)) // done, shouldn't be overdue
                .creator(adminUser)
                .assignee(null)
                .build());
    }

    @Test
    public void testGetDashboardData() throws Exception {
        mockMvc.perform(get("/api/projects/" + project.getId() + "/dashboard")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalTasks").value(3))
                .andExpect(jsonPath("$.overdueTasks").value(1))
                .andExpect(jsonPath("$.tasksByStatus.TO_DO").value(1))
                .andExpect(jsonPath("$.tasksByStatus.IN_PROGRESS").value(1))
                .andExpect(jsonPath("$.tasksByStatus.DONE").value(1))
                .andExpect(jsonPath("$.tasksByAssignee['Member User']").value(2))
                .andExpect(jsonPath("$.tasksByAssignee['Unassigned']").value(1));
    }
}
