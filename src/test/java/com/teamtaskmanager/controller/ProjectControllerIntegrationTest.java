package com.teamtaskmanager.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.teamtaskmanager.config.JwtTokenProvider;
import com.teamtaskmanager.dto.MemberRequest;
import com.teamtaskmanager.dto.ProjectRequest;
import com.teamtaskmanager.entity.ProjectRole;
import com.teamtaskmanager.entity.User;
import com.teamtaskmanager.repository.ProjectMemberRepository;
import com.teamtaskmanager.repository.ProjectRepository;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class ProjectControllerIntegrationTest {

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    private User adminUser;
    private User memberUser;
    private String adminToken;
    private String memberToken;

    @BeforeEach
    public void setup() {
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
    }

    @Test
    public void testCreateProject() throws Exception {
        ProjectRequest request = new ProjectRequest();
        request.setName("New Project");
        request.setDescription("Project Description");

        mockMvc.perform(post("/api/projects")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.name").value("New Project"))
                .andExpect(jsonPath("$.creatorId").value(adminUser.getId()))
                .andExpect(jsonPath("$.currentUserRole").value("ADMIN"));
    }

    @Test
    public void testGetProjects() throws Exception {
        ProjectRequest request = new ProjectRequest();
        request.setName("New Project");

        mockMvc.perform(post("/api/projects")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/projects")
                .header("Authorization", adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("New Project"));
    }

    @Test
    public void testAddMemberToProject() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest();
        projectRequest.setName("New Project");

        MvcResult result = mockMvc.perform(post("/api/projects")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andReturn();

        Long projectId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        MemberRequest memberRequest = new MemberRequest();
        memberRequest.setEmail("member@example.com");
        memberRequest.setRole(ProjectRole.MEMBER);

        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("member@example.com"))
                .andExpect(jsonPath("$.role").value("MEMBER"));
    }

    @Test
    public void testAddMemberUnauthorized() throws Exception {
        ProjectRequest projectRequest = new ProjectRequest();
        projectRequest.setName("New Project");

        MvcResult result = mockMvc.perform(post("/api/projects")
                .header("Authorization", adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(projectRequest)))
                .andReturn();

        Long projectId = objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();

        MemberRequest memberRequest = new MemberRequest();
        memberRequest.setEmail("admin@example.com"); // Not that it matters, request will be rejected
        memberRequest.setRole(ProjectRole.MEMBER);

        mockMvc.perform(post("/api/projects/" + projectId + "/members")
                .header("Authorization", memberToken) // member user tries to add member
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memberRequest)))
                .andExpect(status().isUnauthorized());
    }
}
