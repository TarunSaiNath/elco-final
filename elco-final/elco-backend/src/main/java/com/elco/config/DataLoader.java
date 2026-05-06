package com.elco.config;

import com.elco.entity.*;
import com.elco.entity.enums.*;
import com.elco.dto.compliance.CreateAssignmentRequest;
import com.elco.repository.*;
import com.elco.service.ComplianceService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataLoader implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CourseRepository courseRepository;
    private final CourseSessionRepository sessionRepository;
    private final SkillRepository skillRepository;
    private final UserSkillRepository userSkillRepository;
    private final RoleSkillRepository roleSkillRepository;
    private final LearningPathRepository learningPathRepository;
    private final EnrollmentRepository enrollmentRepository;
    private final CertificationRepository certificationRepository;
    private final SupportCaseRepository supportCaseRepository;
    private final CostAttributionRepository costAttributionRepository;
    private final PasswordEncoder passwordEncoder;
    private final ComplianceService complianceService;
    // US16: retention policy seeding
    private final RetentionPolicyRepository retentionPolicyRepository;

    @Override
    @Transactional
    public void run(String... args) {
        // ── Idempotency guard ─────────────────────────────────────────────────────
        // With MySQL (ddl-auto=update), tables persist across restarts.
        // Only seed data once — if admin user already exists, skip entirely.
        if (userRepository.existsByUsername("admin")) {
            log.info("Database already seeded — skipping DataLoader.");
            return;
        }
        log.info("Loading sample data...");

        Role adminRole      = saveRole(RoleName.ROLE_ADMIN);
        Role learnerRole    = saveRole(RoleName.ROLE_LEARNER);
        Role instructorRole = saveRole(RoleName.ROLE_INSTRUCTOR);
        Role managerRole    = saveRole(RoleName.ROLE_MANAGER);
        Role complianceRole = saveRole(RoleName.ROLE_COMPLIANCE);

        User admin       = createUser("admin",       "admin@elco.com",        "admin123",      "Alex",    "Admin",      "IT",         "Platform Admin",     "IT",         "HQ",  null,             adminRole, learnerRole);
        User instructor1 = createUser("instructor1", "jane.doe@elco.com",     "instructor123", "Jane",    "Doe",        "L&D",        "Senior Trainer",     "L&D",        "HQ",  null,             instructorRole, learnerRole);
        User instructor2 = createUser("instructor2", "john.smith@elco.com",   "instructor123", "John",    "Smith",      "Technology", "Technical Trainer",  "Technology", "HQ",  null,             instructorRole, learnerRole);
        User manager1    = createUser("manager1",    "sarah.manager@elco.com","manager123",    "Sarah",   "Manager",    "Operations", "Team Manager",       "Operations", "NYC", null,             managerRole, learnerRole);
        User compliance1 = createUser("compliance1", "compliance@elco.com",   "compliance123", "Carol",   "Compliance", "Legal",      "Compliance Officer", "Legal",      "HQ",  null,             complianceRole, learnerRole);
        User learner1    = createUser("learner1",    "learner1@elco.com",     "learner123",    "Bob",     "Learner",    "Operations", "Analyst",            "Operations", "NYC", manager1.getId(), learnerRole);
        User learner2    = createUser("learner2",    "learner2@elco.com",     "learner123",    "Alice",   "Learner",    "Technology", "Developer",          "Technology", "HQ",  manager1.getId(), learnerRole);
        User learner3    = createUser("learner3",    "learner3@elco.com",     "learner123",    "Charlie", "Brown",      "Operations", "Analyst",            "Operations", "NYC", manager1.getId(), learnerRole);

        Skill javaSkill          = createSkill("Java Programming",       "Technical",   "Core Java development");
        Skill springSkill        = createSkill("Spring Boot",            "Technical",   "Spring Boot framework");
        Skill sqlSkill           = createSkill("SQL & Databases",        "Technical",   "Database querying and design");
        Skill agileSkill         = createSkill("Agile Methodology",      "Process",     "Scrum, Kanban practices");
        Skill leadershipSkill    = createSkill("Leadership",             "Soft Skills", "Team leadership and management");
        Skill communicationSkill = createSkill("Business Communication", "Soft Skills", "Professional communication");
        Skill securitySkill      = createSkill("Information Security",   "Security",    "Cybersecurity fundamentals");
        Skill dataSkill          = createSkill("Data Analysis",          "Analytics",   "Data analysis and visualization");
        Skill complianceSkill    = createSkill("Regulatory Compliance",  "Compliance",  "Enterprise compliance practices");
        Skill cloudSkill         = createSkill("Cloud Computing",        "Technical",   "AWS/Azure/GCP fundamentals");

        createRoleSkill("Developer",    javaSkill,          ProficiencyLevel.ADVANCED);
        createRoleSkill("Developer",    springSkill,        ProficiencyLevel.INTERMEDIATE);
        createRoleSkill("Developer",    sqlSkill,           ProficiencyLevel.INTERMEDIATE);
        createRoleSkill("Developer",    agileSkill,         ProficiencyLevel.BEGINNER);
        createRoleSkill("Developer",    cloudSkill,         ProficiencyLevel.BEGINNER);
        createRoleSkill("Analyst",      sqlSkill,           ProficiencyLevel.ADVANCED);
        createRoleSkill("Analyst",      dataSkill,          ProficiencyLevel.ADVANCED);
        createRoleSkill("Analyst",      communicationSkill, ProficiencyLevel.INTERMEDIATE);
        createRoleSkill("Analyst",      agileSkill,         ProficiencyLevel.BEGINNER);
        createRoleSkill("Team Manager", leadershipSkill,    ProficiencyLevel.ADVANCED);
        createRoleSkill("Team Manager", communicationSkill, ProficiencyLevel.ADVANCED);
        createRoleSkill("Team Manager", agileSkill,         ProficiencyLevel.INTERMEDIATE);

        addUserSkill(learner1, sqlSkill,           ProficiencyLevel.INTERMEDIATE);
        addUserSkill(learner1, communicationSkill, ProficiencyLevel.INTERMEDIATE);
        addUserSkill(learner2, javaSkill,          ProficiencyLevel.INTERMEDIATE);
        addUserSkill(learner2, springSkill,        ProficiencyLevel.BEGINNER);
        addUserSkill(learner2, sqlSkill,           ProficiencyLevel.BEGINNER);
        addUserSkill(manager1, leadershipSkill,    ProficiencyLevel.ADVANCED);
        addUserSkill(manager1, communicationSkill, ProficiencyLevel.EXPERT);
        addUserSkill(manager1, agileSkill,         ProficiencyLevel.ADVANCED);

        Course java101  = createCourse("Java Fundamentals",
            "Core Java from beginner to intermediate",
            "Technical", 16, BigDecimal.valueOf(299.99), false, null,
            CourseStatus.PUBLISHED, instructor1, Set.of(javaSkill, sqlSkill),
            "ILT", "BEGINNER", "Basic programming knowledge", 4.3, 42, false);

        Course spring01 = createCourse("Spring Boot Masterclass",
            "Build production-ready apps with Spring Boot 3",
            "Technical", 24, BigDecimal.valueOf(399.99), false, null,
            CourseStatus.PUBLISHED, instructor1, Set.of(springSkill, javaSkill),
            "VILT", "INTERMEDIATE", "Java Fundamentals or equivalent", 4.7, 28, true);

        Course data01   = createCourse("Data Analysis with SQL",
            "Advanced SQL for BI and analytics",
            "Analytics", 12, BigDecimal.valueOf(249.99), false, null,
            CourseStatus.PUBLISHED, instructor2, Set.of(sqlSkill, dataSkill),
            "SELF_PACED", "INTERMEDIATE", "Basic SQL knowledge", 4.1, 56, false);

        Course agile01  = createCourse("Agile & Scrum Fundamentals",
            "Intro to Agile methodology and Scrum",
            "Process", 8, BigDecimal.valueOf(149.99), false, null,
            CourseStatus.PUBLISHED, instructor1, Set.of(agileSkill),
            "SELF_PACED", "BEGINNER", null, 4.5, 73, true);

        Course lead01   = createCourse("Leadership Excellence",
            "Develop leadership skills for modern managers",
            "Soft Skills", 16, BigDecimal.valueOf(499.99), false, null,
            CourseStatus.PUBLISHED, instructor2, Set.of(leadershipSkill, communicationSkill),
            "ILT", "ADVANCED", "2+ years people management experience", 4.8, 31, true);

        Course sec01    = createCourse("Information Security Fundamentals",
            "Essential cybersecurity for all employees",
            "Security", 4, BigDecimal.ZERO, true, "ROLE_ADMIN,ROLE_LEARNER,ROLE_INSTRUCTOR,ROLE_MANAGER",
            CourseStatus.PUBLISHED, instructor2, Set.of(securitySkill, complianceSkill),
            "VILT", "BEGINNER", null, 3.9, 120, false);

        Course comp01   = createCourse("Annual Compliance Training",
            "Mandatory regulatory compliance training",
            "Compliance", 3, BigDecimal.ZERO, true, "ROLE_ADMIN,ROLE_LEARNER,ROLE_INSTRUCTOR,ROLE_MANAGER",
            CourseStatus.PUBLISHED, instructor2, Set.of(complianceSkill),
            "SELF_PACED", "BEGINNER", null, 3.5, 200, true);

        Course cloud01  = createCourse("Cloud Computing Essentials",
            "Introduction to cloud platforms and services",
            "Technical", 20, BigDecimal.valueOf(349.99), false, null,
            CourseStatus.PUBLISHED, instructor1, Set.of(cloudSkill),
            "VILT", "INTERMEDIATE", "Basic networking concepts", 4.2, 48, true);

        Course comm01   = createCourse("Business Communication Skills",
            "Professional writing and presentation techniques",
            "Soft Skills", 8, BigDecimal.valueOf(199.99), false, null,
            CourseStatus.PUBLISHED, instructor2, Set.of(communicationSkill),
            "SELF_PACED", "BEGINNER", null, 4.0, 89, false);

        Course draft01  = createCourse("Advanced Kubernetes",
            "Container orchestration deep dive",
            "Technical", 30, BigDecimal.valueOf(599.99), false, null,
            CourseStatus.DRAFT, instructor1, Set.of(cloudSkill),
            "ILT", "ADVANCED", "Docker and container basics", null, 0, false);

        CourseSession s1   = createSession(java101,  instructor1, LocalDateTime.now().plusDays(10),  LocalDateTime.now().plusDays(12),             "Building A, Room 101", false, null,                                        30);
        CourseSession s2   = createSession(spring01, instructor1, LocalDateTime.now().plusDays(20),  LocalDateTime.now().plusDays(22),             "Virtual",              true,  "https://zoom.us/j/elco-spring-boot",       50);
        CourseSession s3   = createSession(data01,   instructor2, LocalDateTime.now().plusDays(5),   LocalDateTime.now().plusDays(5).plusHours(8), "Building B, Lab 202",  false, null,                                        20);
        CourseSession s4   = createSession(sec01,    instructor2, LocalDateTime.now().plusDays(3),   LocalDateTime.now().plusDays(3).plusHours(4), "Virtual",              true,  "https://teams.microsoft.com/elco-security",100);
        CourseSession past = createSession(java101,  instructor1, LocalDateTime.now().minusDays(30), LocalDateTime.now().minusDays(28),            "Building A, Room 101", false, null,                                        25);
        past.setStatus(SessionStatus.COMPLETED); past.setEnrolledCount(20); sessionRepository.save(past);
        CourseSession s5   = createSession(lead01,   instructor2, LocalDateTime.now().plusDays(15),  LocalDateTime.now().plusDays(17),             "Conference Room C",    false, null,                                        15);

        createEnrollment(learner1, s1, EnrollmentStatus.ENROLLED);
        createEnrollment(learner1, s4, EnrollmentStatus.ENROLLED);
        createEnrollment(learner2, s2, EnrollmentStatus.ENROLLED);
        createEnrollment(learner2, s3, EnrollmentStatus.ENROLLED);
        createEnrollment(manager1, s5, EnrollmentStatus.ENROLLED);
        createEnrollment(learner3, s1, EnrollmentStatus.ENROLLED);

        Enrollment c1 = createEnrollment(learner1, past, EnrollmentStatus.COMPLETED);
        c1.setCompletedAt(LocalDateTime.now().minusDays(27)); c1.setCompletionScore(88); enrollmentRepository.save(c1);
        Enrollment c2 = createEnrollment(learner2, past, EnrollmentStatus.COMPLETED);
        c2.setCompletedAt(LocalDateTime.now().minusDays(27)); c2.setCompletionScore(92); enrollmentRepository.save(c2);

        createCertification(learner1, java101, "ELCO-CERT-L1-JAVA-001", 88);
        createCertification(learner2, java101, "ELCO-CERT-L2-JAVA-001", 92);
        Certification exp = createCertification(learner3, agile01, "ELCO-CERT-L3-AGILE-001", 75);
        exp.setExpiryDate(LocalDate.now().minusDays(10)); exp.setStatus(CertificationStatus.EXPIRED); certificationRepository.save(exp);
        Certification soon = createCertification(manager1, lead01, "ELCO-CERT-M1-LEAD-001", 95);
        soon.setExpiryDate(LocalDate.now().plusDays(20)); certificationRepository.save(soon);

        createLearningPath(admin, "Full Stack Java Developer Path",
            "Complete path from Java basics to Spring Boot", "Developer", 60,
            new Course[]{java101, spring01, cloud01}, new boolean[]{true, true, false},
            "APPROVED", LocalDate.now().plusMonths(3));

        createLearningPath(admin, "Data Analytics Mastery",
            "Become a data-driven analyst", "Analyst", 28,
            new Course[]{data01, comm01}, new boolean[]{true, false},
            "APPROVED", LocalDate.now().plusMonths(2));

        createLearningPath(admin, "New Manager Excellence Program",
            "Skills for first-time managers", "Team Manager", 32,
            new Course[]{lead01, agile01}, new boolean[]{true, true},
            "PENDING_REVIEW", LocalDate.now().plusMonths(4));

        SupportCase sc1 = new SupportCase();
        sc1.setUser(learner1); sc1.setTitle("Cannot access Spring Boot course materials");
        sc1.setDescription("When I click on the course content link, I get a 404 error.");
        sc1.setStatus(CaseStatus.OPEN); sc1.setPriority(Priority.HIGH); sc1.setCategory("Technical Issue");
        sc1.setCaseNumber("CS-2024-DEMO1"); sc1.setSlaDeadline(LocalDateTime.now().plusHours(48));
        supportCaseRepository.save(sc1);

        SupportCase sc2 = new SupportCase();
        sc2.setUser(learner2); sc2.setTitle("Certificate not generated after completion");
        sc2.setDescription("I completed Java Fundamentals 3 days ago with score 92% but no certificate.");
        sc2.setStatus(CaseStatus.IN_PROGRESS); sc2.setPriority(Priority.MEDIUM); sc2.setCategory("Certification");
        sc2.setCaseNumber("CS-2024-DEMO2"); sc2.setAssignedTo(admin); sc2.setSlaDeadline(LocalDateTime.now().plusHours(24));
        supportCaseRepository.save(sc2);

        int yr = LocalDate.now().getYear(), mo = LocalDate.now().getMonthValue();
        createCost("Operations", java101.getId(),  s1.getId(), learner1.getId(), BigDecimal.valueOf(299.99), yr, mo,             "CC-OPS-001");
        createCost("Technology", spring01.getId(), s2.getId(), learner2.getId(), BigDecimal.valueOf(399.99), yr, mo,             "CC-TEC-001");
        createCost("Technology", data01.getId(),   s3.getId(), learner2.getId(), BigDecimal.valueOf(249.99), yr, mo,             "CC-TEC-001");
        createCost("Operations", sec01.getId(),    s4.getId(), null,             BigDecimal.ZERO,            yr, mo,             "CC-OPS-001");
        createCost("Operations", lead01.getId(),   s5.getId(), manager1.getId(), BigDecimal.valueOf(499.99), yr, mo > 1 ? mo-1 : 12, "CC-OPS-001");

        createComplianceAssignment(sec01.getId(), "Operations", null, "ANNUAL",
            LocalDate.now().minusYears(1).minusDays(30), 7,
            "Annual security training with a 7-day grace period for Operations.");
        createComplianceAssignment(comp01.getId(), null, "ROLE_LEARNER", "QUARTERLY",
            LocalDate.now().minusMonths(3).minusDays(10), 5,
            "Quarterly learner compliance training with a 5-day grace period.");
        complianceService.processRecurrenceCycles();
        complianceService.markCompliant(learner1.getId(), sec01.getId(), LocalDateTime.now().minusDays(5), 97);
        complianceService.markCompliant(learner2.getId(), comp01.getId(), LocalDateTime.now().minusDays(2), 91);

        // US16: seed default retention policies
        seedRetentionPolicies();

        log.info("Data loaded. Logins: admin/admin123 | learner1/learner123 | instructor1/instructor123 | manager1/manager123 | compliance1/compliance123");
    }

    // ─── US16: Retention policy seeding ──────────────────────────────────────

    private void seedRetentionPolicies() {
        seedPolicy(DataType.AUDIT_LOGS,         365,  true,
                "Audit logs retained for 1 year, then auto-purged.");
        seedPolicy(DataType.ENROLLMENTS,        1825, false,
                "Enrollment records retained 5 years (legal requirement). Manual purge only.");
        seedPolicy(DataType.CERTIFICATIONS,     2555, false,
                "Certification records retained 7 years per regulatory requirement.");
        seedPolicy(DataType.SUPPORT_CASES,      730,  false,
                "Support cases retained 2 years then reviewed.");
        seedPolicy(DataType.ASSESSMENT_RESULTS, 1095, false,
                "Assessment results retained 3 years for audit purposes.");
        seedPolicy(DataType.PII_USER_DATA,      1095, false,
                "PII retained 3 years after last activity. Erasure via DSR workflow only.");
        log.info("Retention policies seeded (US16)");
    }

    private void seedPolicy(DataType type, int days, boolean autoPurge, String description) {
        retentionPolicyRepository.findByDataType(type).orElseGet(() -> {
            RetentionPolicy p = new RetentionPolicy();
            p.setDataType(type);
            p.setRetentionDays(days);
            p.setAutoPurgeEnabled(autoPurge);
            p.setDescription(description);
            p.setLastPurgeCount(0L);
            return retentionPolicyRepository.save(p);
        });
    }

    // ─── Existing helpers (unchanged) ─────────────────────────────────────────

    private Role saveRole(RoleName name) {
        return roleRepository.findByName(name).orElseGet(() -> roleRepository.save(new Role(name)));
    }

    private void createComplianceAssignment(Long courseId, String orgUnit, String role,
                                            String recurrence, LocalDate anchor,
                                            int graceDays, String notes) {
        CreateAssignmentRequest req = new CreateAssignmentRequest();
        req.setCourseId(courseId);
        req.setTargetOrgUnit(orgUnit);
        req.setTargetRole(role);
        req.setRecurrence(recurrence);
        req.setRecurrenceAnchor(anchor);
        req.setGracePeriodDays(graceDays);
        req.setNotes(notes);
        complianceService.createAssignment(req);
    }

    private User createUser(String username, String email, String password, String firstName,
                            String lastName, String dept, String jobTitle, String orgUnit,
                            String location, Long managerId, Role... roles) {
        if (userRepository.existsByUsername(username)) {
            User existing = userRepository.findByUsername(username).orElseThrow();
            existing.setFirstName(firstName); existing.setLastName(lastName);
            existing.setDepartment(dept); existing.setJobTitle(jobTitle);
            existing.setOrgUnit(orgUnit); existing.setLocation(location);
            existing.setManagerId(managerId); existing.setActive(true);
            Set<Role> rs = new HashSet<>(); for (Role r : roles) rs.add(r); existing.setRoles(rs);
            return userRepository.save(existing);
        }
        User u = new User();
        u.setUsername(username); u.setEmail(email); u.setPassword(passwordEncoder.encode(password));
        u.setFirstName(firstName); u.setLastName(lastName); u.setDepartment(dept);
        u.setJobTitle(jobTitle); u.setOrgUnit(orgUnit); u.setLocation(location);
        u.setManagerId(managerId); u.setActive(true);
        Set<Role> rs = new HashSet<>(); for (Role r : roles) rs.add(r); u.setRoles(rs);
        return userRepository.save(u);
    }

    private Skill createSkill(String name, String cat, String desc) {
        return skillRepository.findByNameIgnoreCase(name).orElseGet(() -> {
            Skill s = new Skill(); s.setName(name); s.setCategory(cat); s.setDescription(desc);
            return skillRepository.save(s);
        });
    }

    private void createRoleSkill(String roleName, Skill skill, ProficiencyLevel level) {
        if (!roleSkillRepository.existsByRoleNameAndSkillId(roleName, skill.getId())) {
            RoleSkill rs = new RoleSkill(); rs.setRoleName(roleName); rs.setSkill(skill); rs.setRequiredLevel(level);
            roleSkillRepository.save(rs);
        }
    }

    private void addUserSkill(User user, Skill skill, ProficiencyLevel level) {
        if (!userSkillRepository.existsByUserIdAndSkillId(user.getId(), skill.getId())) {
            UserSkill us = new UserSkill(); us.setUser(user); us.setSkill(skill);
            us.setProficiencyLevel(level); us.setAcquiredDate(LocalDate.now().minusDays(60));
            userSkillRepository.save(us);
        }
    }

    private Course createCourse(String title, String desc, String cat, int hours, BigDecimal cost,
                                boolean mandatory, String mandatoryForRoles, CourseStatus status,
                                User instructor, Set<Skill> skills,
                                String modality, String level, String prerequisites,
                                Double rating, int ratingCount, boolean hasCertification) {
        // Idempotent: return existing course if title already exists
        List<Course> existing = courseRepository.findByStatus(CourseStatus.PUBLISHED);
        existing.addAll(courseRepository.findByStatus(CourseStatus.DRAFT));
        for (Course ec : existing) { if (ec.getTitle().equals(title)) return ec; }
        Course c = new Course();
        c.setTitle(title); c.setDescription(desc); c.setCategory(cat);
        c.setDurationHours(hours); c.setCost(cost); c.setMandatory(mandatory);
        c.setMandatoryForRoles(mandatoryForRoles); c.setStatus(status); c.setInstructor(instructor);
        c.setVersion("1.0"); c.setSkillsTaught(skills != null ? skills : new HashSet<>());
        c.setModality(modality != null ? modality : "SELF_PACED");
        c.setLevel(level);
        c.setPrerequisites(prerequisites);
        c.setRating(rating != null ? rating : 0.0);
        c.setRatingCount(ratingCount);
        c.setHasCertification(hasCertification);
        return courseRepository.save(c);
    }

    private CourseSession createSession(Course course, User instructor, LocalDateTime start,
                                        LocalDateTime end, String location, boolean virtual,
                                        String link, int capacity) {
        CourseSession s = new CourseSession(); s.setCourse(course); s.setInstructor(instructor);
        s.setStartDate(start); s.setEndDate(end); s.setLocation(location); s.setVirtual(virtual);
        s.setVirtualLink(link); s.setCapacity(capacity); s.setEnrolledCount(0);
        s.setStatus(SessionStatus.SCHEDULED); return sessionRepository.save(s);
    }

    private Enrollment createEnrollment(User user, CourseSession session, EnrollmentStatus status) {
        if (enrollmentRepository.existsByUserIdAndSessionId(user.getId(), session.getId()))
            return enrollmentRepository.findByUserIdAndSessionId(user.getId(), session.getId()).orElseThrow();
        Enrollment e = new Enrollment(); e.setUser(user); e.setSession(session); e.setStatus(status);
        e.setEnrolledAt(LocalDateTime.now().minusDays(5));
        session.setEnrolledCount(session.getEnrolledCount() + 1); sessionRepository.save(session);
        return enrollmentRepository.save(e);
    }

    private Certification createCertification(User user, Course course, String num, int score) {
        if (certificationRepository.existsByUserIdAndCourseId(user.getId(), course.getId()))
            return certificationRepository.findByUserIdAndCourseId(user.getId(), course.getId()).orElseThrow();
        Certification c = new Certification(); c.setUser(user); c.setCourse(course);
        c.setCertificateNumber(num); c.setIssuedDate(LocalDate.now().minusDays(20));
        c.setExpiryDate(LocalDate.now().plusYears(2)); c.setStatus(CertificationStatus.ACTIVE); c.setScore(score);
        return certificationRepository.save(c);
    }

    private void createCost(String dept, Long courseId, Long sessionId, Long userId,
                            BigDecimal cost, int year, int month, String costCenter) {
        CostAttribution ca = new CostAttribution(); ca.setDepartment(dept); ca.setCostCenter(costCenter);
        ca.setCourseId(courseId); ca.setSessionId(sessionId); ca.setUserId(userId);
        ca.setCost(cost); ca.setYear(year); ca.setMonth(month); costAttributionRepository.save(ca);
    }

    private void createLearningPath(User creator, String name, String desc, String targetRole,
                                    int hours, Course[] courses, boolean[] mandatory,
                                    String approvalStatus, LocalDate deadline) {
        LearningPath lp = new LearningPath(); lp.setName(name); lp.setDescription(desc);
        lp.setTargetRole(targetRole); lp.setEstimatedHours(hours);
        lp.setCreatedByUser(creator); lp.setActive(true);
        lp.setApprovalStatus(approvalStatus);
        lp.setPathVersion(1);
        lp.setDeadline(deadline);
        for (int i = 0; i < courses.length; i++) {
            LearningPathItem item = new LearningPathItem(); item.setLearningPath(lp);
            item.setCourse(courses[i]); item.setOrderIndex(i + 1); item.setMandatory(mandatory[i]);
            lp.getItems().add(item);
        }
        learningPathRepository.save(lp);
    }
}
