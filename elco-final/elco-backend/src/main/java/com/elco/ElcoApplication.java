package com.elco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

@SpringBootApplication
@EnableJpaAuditing(auditorAwareRef = "auditAwareImpl")
public class ElcoApplication {

    public static void main(String[] args) {
        SpringApplication.run(ElcoApplication.class, args);
        System.out.println("\n========================================");
        System.out.println("  ELCO - Enterprise Learning Orchestrator");
        System.out.println("  Backend running at: http://localhost:8080");
        System.out.println("  Swagger UI:         http://localhost:8080/swagger-ui.html");
        System.out.println("  H2 Console:         http://localhost:8080/h2-console");
        System.out.println("========================================\n");
    }
}
