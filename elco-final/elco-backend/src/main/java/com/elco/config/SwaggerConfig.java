package com.elco.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI elcoOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("ELCO - Enterprise Learning Orchestrator API")
                        .description("""
                            Complete REST API for the Enterprise Learning Orchestrator platform.
                            
                            **Features:**
                            - Course Search & Discovery (US01)
                            - Enrollment with Waitlist (US02)
                            - Learning Paths (US03)
                            - Certification Tracking (US04)
                            - Mandatory Training (US05)
                            - Content Lifecycle (US07)
                            - Instructor Sessions (US08)
                            - Skill Gap Analysis (US09)
                            - Team Dashboard (US10)
                            - Support Cases (US11)
                            - KPI & Reporting (US13, US14)
                            - RBAC (US15)
                            - Audit Logs (US16)
                            
                            **Default credentials:**
                            - Admin: `admin` / `admin123`
                            - Learner: `learner1` / `learner123`
                            - Instructor: `instructor1` / `instructor123`
                            """)
                        .version("1.0.0")
                        .contact(new Contact().name("ELCO Team").email("elco@elco.com"))
                        .license(new License().name("Internal Use Only")))
                .servers(List.of(
                        new Server().url("http://localhost:8080").description("Local Development")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth", new SecurityScheme()
                                .name("bearerAuth")
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Enter JWT token")));
    }
}
