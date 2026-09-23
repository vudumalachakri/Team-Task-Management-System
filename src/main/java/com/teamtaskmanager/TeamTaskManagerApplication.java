package com.teamtaskmanager;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Autowired;
import com.teamtaskmanager.repository.UserRepository;

@SpringBootApplication
public class TeamTaskManagerApplication {

    @Autowired
    private UserRepository userRepository;

    public static void main(String[] args) {
        SpringApplication.run(TeamTaskManagerApplication.class, args);
    }

    @Bean
    public CommandLineRunner diagnosticRunner() {
        return args -> {
            System.out.println("=== DB USER DIAGNOSTIC ===");
            try {
                userRepository.findAll().forEach(user -> {
                    System.out.println("USER ID: " + user.getId());
                    System.out.println("NAME: " + user.getName());
                    System.out.println("EMAIL: " + user.getEmail());
                    System.out.println("HASH: " + user.getPassword());
                    System.out.println("--------------------------");
                });
            } catch (Exception e) {
                System.out.println("Error reading users: " + e.getMessage());
            }
            System.out.println("==========================");
        };
    }
}
