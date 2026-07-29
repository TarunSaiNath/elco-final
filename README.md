# ELCO — Enterprise Learning & Certification Orchestrator

> A full-stack enterprise platform for managing learning programs, certifications, compliance training, skill development, and analytics — built with Spring Boot 3.2, React 18 + TypeScript, and MySQL.

---

## Table of Contents

- [Overview](#overview)
- [Tech Stack](#tech-stack)
- [Features](#features)
- [Architecture](#architecture)
- [Project Structure](#project-structure)
- [Getting Started](#getting-started)
- [Environment Variables](#environment-variables)
- [API Overview](#api-overview)
- [Roles & Permissions](#roles--permissions)
- [Agile Development](#agile-development)
- [Team](#team)
- [License](#license)

---

## Overview

ELCO is an enterprise-grade Learning & Certification Orchestrator designed to unify how organisations manage employee upskilling, regulatory compliance, and certification lifecycles. It provides a single platform for employees to discover and enroll in learning programs, for compliance officers to enforce mandatory training, for instructors to manage live sessions, and for managers and administrators to track progress, analyse skill gaps, and ensure data governance.

---

## Tech Stack

| Layer | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.2, Spring Security, Spring Data JPA |
| Frontend | React 18, TypeScript, Vite, Chart.js, React Router v6 |
| Database | MySQL 8.0 |
| Authentication | JWT (stateless), Role-based Access Control |
| Build Tools | Maven (backend), npm (frontend) |
| API Documentation | Springdoc OpenAPI / Swagger UI |
| Testing | JUnit 5, Mockito, Spring Boot Test |
| Accessibility | axe-core (WCAG 2.1 audit pipeline) |

---

## Features

### Learner Experience
- **Course Search** — Full-text search across the catalog using MySQL MATCH AGAINST, with filters for keyword, skill, role, modality (ILT / VILT / e-learning / blended), level, and rating
- **One-Click Enrollment** — Atomic seat booking with waitlist promotion; email confirmation via `EmailService`
- **AI Learning Paths** — Personalised learning paths aligned to role and manager-approved goals, with progress tracking
- **Skills Profile & Gap View** — Individual skill radar chart showing proficiency vs target role; recommended courses derived from gaps
- **Support Case System** — Case management tied to learner and course, with SLA tracking and breach alerting

### Training & Compliance
- **Certification Tracking** — Lifecycle management (Valid / Due Soon / Expired) with 60/30/7-day reminder scheduler
- **Bulk Certificate Upload** — Up to 500 rows per request with per-row validation and error reporting
- **Mandatory Training Assignment** — Bulk assignment by org unit, role, or location; annual/quarterly recurrence with grace periods
- **Content Lifecycle Management** — Draft → Review → Publish → Archive workflow with version diffing, rollback, and nightly deprecation job
- **Role-Based Access Control** — Five predefined roles with JWT-stateless auth, `@PreAuthorize` guards, and full audit trail

### Assessment & Sessions
- **Proctored Assessments** — Randomised question bank, time-limiting, auto-submit, SHA-256 tamper-evident result hashing, and incident detection (copy-paste, identity mismatch, time exceeded)
- **ILT/VILT Session Management** — Session creation, capacity management, QR/OTP attendance codes, post-session survey with 4-dimension rating aggregation
- **Team Skills Dashboard** — Heatmap grid of skill proficiency across a manager's direct team, with gap cluster detection and suggested learning

### Platform Intelligence
- **WCAG 2.1 Accessibility Auditing** — Nine-criteria automated audit pipeline for course content, alternative format management (SRT/VTT, audio description, sign language), and 48-hour SLA support case routing
- **KPI Dashboard** — Enrolment, completion, time-to-complete, and satisfaction trends with segmentation by department, course category, and role; scheduled CSV reports (weekly/monthly)
- **Cost & ROI Attribution** — Per-course cost attribution to cost centres; ROI index formula (40% completion + 30% certification + 20% satisfaction + 10% avg score)
- **GDPR Data Governance** — Configurable retention policies per data type, nightly purge job, DSR lifecycle (Access / Erasure / Rectification / Portability) with 30-day SLA and breach detection

---

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                      React 18 + TypeScript               │
│   CourseSearch │ Enrollment │ Dashboard │ DataPrivacy … │
│                  Axios + JWT Interceptor                  │
└──────────────────────────┬──────────────────────────────┘
                           │ HTTP / REST (JSON)
┌──────────────────────────▼──────────────────────────────┐
│              Spring Boot 3.2 REST API                    │
│  Controllers → Services → Repositories (Spring Data JPA)│
│  Spring Security │ JWT Filter │ @PreAuthorize            │
│  Scheduled Jobs: Reminder │ Recurrence │ Purge │ Reports │
└──────────────────────────┬──────────────────────────────┘
                           │ JPA / JDBC
┌──────────────────────────▼──────────────────────────────┐
│                      MySQL 8.0                           │
│  Courses │ Enrollments │ Certifications │ Skills         │
│  Sessions │ Assessments │ DSR │ RetentionPolicies …     │
└─────────────────────────────────────────────────────────┘
```

The backend follows a layered architecture: REST Controllers handle HTTP, Services contain business logic, Repositories handle persistence via JPA. Cross-cutting concerns (auth, audit logging, email) are injected as shared Spring beans.

---

## Project Structure

```
elco/
├── backend/
│   ├── src/main/java/com/elco/
│   │   ├── config/          # SecurityConfig, JwtConfig, SwaggerConfig
│   │   ├── controller/      # REST controllers per domain
│   │   ├── service/         # Business logic services
│   │   ├── repository/      # Spring Data JPA repositories
│   │   ├── entity/          # JPA entities
│   │   ├── dto/             # Request/Response DTOs with @Valid
│   │   ├── scheduler/       # @Scheduled jobs (Reminder, Recurrence, Purge, Reports)
│   │   ├── security/        # JwtAuthFilter, AuthService, AuditService
│   │   └── exception/       # Global exception handler
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── db/migration/    # Schema & seed scripts
│   └── pom.xml
│
├── frontend/
│   ├── src/
│   │   ├── components/
│   │   │   └── charts/      # Shared Chart.js config library
│   │   ├── pages/           # CourseSearch, Enrollment, Dashboard, …
│   │   ├── context/         # AuthContext (JWT storage & route guards)
│   │   ├── api/             # Axios instance + interceptors
│   │   └── types/           # TypeScript interfaces
│   ├── index.html
│   └── package.json
│
└── docs/
    └── shared-services.md   # EmailService, AuditService, DataLoader contracts
```

---

## Getting Started

### Prerequisites

- Java 17+
- Node.js 18+
- MySQL 8.0
- Maven 3.9+

### 1. Clone the repository

```bash
git clone https://github.com/<your-org>/elco.git
cd elco
```

### 2. Set up the database

```sql
CREATE DATABASE elco_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'elco_user'@'localhost' IDENTIFIED BY 'your_password';
GRANT ALL PRIVILEGES ON elco_db.* TO 'elco_user'@'localhost';
FLUSH PRIVILEGES;
```

### 3. Configure the backend

Copy the example properties file and fill in your values:

```bash
cd backend
cp src/main/resources/application.properties.example src/main/resources/application.properties
```

Then edit `application.properties` (see [Environment Variables](#environment-variables)).

### 4. Run the backend

```bash
cd backend
mvn clean install
mvn spring-boot:run
```

The API starts at `http://localhost:8080`. Swagger UI is available at `http://localhost:8080/swagger-ui/index.html`.

### 5. Run the frontend

```bash
cd frontend
npm install
npm run dev
```

The React app starts at `http://localhost:5173`.

---

## Environment Variables

Set these in `backend/src/main/resources/application.properties`:

```properties
# Database
spring.datasource.url=jdbc:mysql://localhost:3306/elco_db
spring.datasource.username=elco_user
spring.datasource.password=your_password

# JWT
jwt.secret=your_jwt_secret_key_min_32_chars
jwt.expiration.ms=86400000

# Email (SMTP)
spring.mail.host=smtp.yourdomain.com
spring.mail.port=587
spring.mail.username=noreply@yourdomain.com
spring.mail.password=your_smtp_password
spring.mail.properties.mail.smtp.auth=true
spring.mail.properties.mail.smtp.starttls.enable=true

# Scheduled jobs
elco.scheduler.retention.cron=0 0 2 * * ?
elco.scheduler.report.weekly.cron=0 0 8 ? * MON
elco.scheduler.report.monthly.cron=0 0 8 1 * ?
elco.scheduler.reminder.cron=0 0 9 * * ?
```

---

## API Overview

All endpoints are prefixed with `/api/v1`. Authentication uses Bearer JWT tokens.

| Domain | Base Path | Key Endpoints |
|---|---|---|
| Auth | `/auth` | `POST /login`, `POST /refresh` |
| Courses | `/courses` | `GET /search`, `GET /{id}` |
| Enrollment | `/enrollments` | `POST /`, `GET /my`, `DELETE /{id}` |
| Learning Paths | `/learning-paths` | `GET /`, `POST /`, `PUT /{id}/approve` |
| Skills | `/skills` | `GET /profile`, `PUT /proficiency`, `GET /gaps` |
| Certifications | `/certifications` | `GET /`, `POST /upload`, `GET /status` |
| Compliance | `/compliance` | `POST /assign`, `GET /status`, `GET /non-compliant` |
| Assessments | `/assessments` | `POST /start`, `POST /submit`, `GET /result/{id}` |
| Sessions | `/sessions` | `POST /`, `GET /`, `POST /{id}/attend`, `GET /{id}/qr` |
| Support Cases | `/support` | `POST /`, `GET /`, `PUT /{id}/resolve` |
| Team Skills | `/manager/team-skills` | `GET /` |
| KPI Dashboard | `/kpi` | `GET /trends`, `GET /segmented`, `GET /export/csv` |
| Cost & ROI | `/cost` | `GET /attribution`, `GET /roi` |
| Accessibility | `/accessibility` | `GET /audit/{courseId}`, `POST /formats` |
| Data Privacy | `/dsr` | `POST /`, `GET /{id}/status`, `GET /retention-policies` |
| Audit Log | `/admin/audit` | `GET /` |

Full Swagger documentation is auto-generated and available at `/swagger-ui/index.html` when the backend is running.

---

## Roles & Permissions

| Role | Key Permissions |
|---|---|
| **Employee** | Search courses, enroll, view own profile & skills, manage support cases |
| **People Manager** | All Employee permissions + view team skills dashboard |
| **Instructor** | Create & manage sessions, view attendance, trigger post-session surveys |
| **L&D Administrator** | Manage courses, assign compliance training, view KPI dashboard, run reports |
| **Compliance Officer** | View certification status, invalidate assessment results, configure retention, manage DSRs |
| **IT Administrator** | Manage users, roles, data scoping, and audit logs |

Role assignment is managed by IT Administrators. Each JWT token carries the user's role and is validated on every request by `JwtAuthFilter`.








