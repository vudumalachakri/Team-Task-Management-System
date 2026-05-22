package com.teamtaskmanager.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamtaskmanager.config.JwtTokenProvider;
import com.teamtaskmanager.dto.TaskRequest;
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
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class TaskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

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
    private String memberToken;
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
        memberToken = "Bearer " + tokenProvider.generateToken(memberUser.getEmail());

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
    }

    @Test
    public void testCreateTask() throws Exception {
        TaskRequest taskRequest = new TaskRequest();
        taskRequest.setTitle("New Task");
        taskRequest.setDescription("Task Description");
        taskRequest.setDueDate(LocalDate.now().plusDays(5));
        taskRequest.setPriority(TaskPriority.HIGH);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.title").value("New Task"))
                .andExpect(jsonPath("$.priority").value("HIGH"))
                .andExpect(jsonPath("$.status").value("TO_DO"));
    }

    @Test
    public void testCreateTaskUnauthorized() throws Exception {
        TaskRequest taskRequest = new TaskRequest();
        taskRequest.setTitle("New Task");
        taskRequest.setPriority(TaskPriority.HIGH);

        mockMvc.perform(post("/api/projects/" + project.getId() + "/tasks")
                .header("Authorization", memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(taskRequest)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void testAssignTask() throws Exception {
        Task task = Task.builder()
                .project(project)
                .title("Unassigned Task")
                .priority(TaskPriority.MEDIUM)
                .status(TaskStatus.TO_DO)
                .creator(adminUser)
                .build();
        task = taskRepository.save(task);

        mockMvc.perform(put("/api/projects/" + project.getId() + "/tasks/" + task.getId() + "/assign")
                .header("Authorization", adminToken)
                .param("assigneeId", memberUser.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(memberUser.getId()));
    }

    @Test
    public void testUpdateTaskStatusAsMember() throws Exception {
        Task task = Task.builder()
                .project(project)
                .title("Assigned Task")
                .priority(TaskPriority.MEDIUM)
                .status(TaskStatus.TO_DO)
                .creator(adminUser)
                .assignee(memberUser)
                .build();
        task = taskRepository.save(task);

        mockMvc.perform(put("/api/projects/" + project.getId() + "/tasks/" + task.getId() + "/status")
                .header("Authorization", memberToken)
                .param("status", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    public void testUpdateTaskStatusUnassignedMemberUnauthorized() throws Exception {
        Task task = Task.builder()
                .project(project)
                .title("Assigned Task")
                .priority(TaskPriority.MEDIUM)
                .status(TaskStatus.TO_DO)
                .creator(adminUser)
                // not assigned to memberUser
                .build();
        task = taskRepository.save(task);

        mockMvc.perform(put("/api/projects/" + project.getId() + "/tasks/" + task.getId() + "/status")
                .header("Authorization", memberToken)
                .param("status", "IN_PROGRESS"))
                .andExpect(status().isUnauthorized());
    }
}
