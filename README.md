# DevConnect API — Lab 01 (Group A)

Spring Boot REST API for the **Developer** and **Project** modules, built on the Group A starter (`ayushsharmasst/DevConnect-2`) using DTO contracts at the API boundary, dedicated mappers, service-layer business rules, and Spring Data JPA repositories.

---

## 1. Setup & Database Configuration

### Prerequisites
- Java 17+ (tested on Java 25 LTS with the included Maven wrapper `mvnw` / `mvnw.cmd`)
- PostgreSQL 14+ (default profile) **or** use the included file-based `h2` profile if PostgreSQL is not installed locally

### Option A — PostgreSQL (Default)
1. Create the database and user locally:
   ```sql
   CREATE DATABASE devconnecta;
   CREATE USER devconnect_a WITH PASSWORD '<your-password>';
   GRANT ALL PRIVILEGES ON DATABASE devconnecta TO devconnect_a;
   ```
2. Provide credentials via environment variables (**passwords are never committed**):
   - **PowerShell (Windows):**
     ```powershell
     $env:DB_URL = "jdbc:postgresql://localhost:5432/devconnecta"
     $env:DB_USERNAME = "devconnect_a"
     $env:DB_PASSWORD = "<your-password>"
     .\mvnw.cmd spring-boot:run
     ```
   - **Bash (macOS / Linux):**
     ```bash
     export DB_URL="jdbc:postgresql://localhost:5432/devconnecta"
     export DB_USERNAME="devconnect_a"
     export DB_PASSWORD="<your-password>"
     ./mvnw spring-boot:run
     ```

### Option B — Local File-Based H2 Profile (PostgreSQL Compatibility Mode)
Runs with zero external DB setup and persists data to `./data/devconnect.mv.db` (ignored by git) so records survive application restarts:
```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
```

### Running Automated Tests
```powershell
.\mvnw.cmd test
```
Tests run against an in-memory H2 database configured in `src/test/resources/application.properties`.

---

## 2. Endpoint Reference

Base URL: `http://localhost:8080`

### Health
| Method | Path | Description | Status |
|---|---|---|---|
| `GET` | `/health` | Plain-text liveness check | `200` |
| `GET` | `/api/v1/status` | JSON application status & timestamp | `200` |

### Developer Module (`/api/v1/developers`)
| Method | Path | Description | Success | Error Codes |
|---|---|---|---|---|
| `POST` | `/api/v1/developers` | Create a developer | `201 Created` | `400`, `409` (duplicate email/phone) |
| `GET` | `/api/v1/developers` | List developers (`page`, `size`, `sortBy`, `order`) | `200 OK` | `400` (invalid paging/sort) |
| `GET` | `/api/v1/developers/{id}` | Retrieve developer by ID | `200 OK` | `404` |
| `PUT` | `/api/v1/developers/{id}` | Full update of developer | `200 OK` | `400`, `404`, `409` |
| `PATCH` | `/api/v1/developers/{id}` | Partial update of developer | `200 OK` | `400`, `404`, `409` |
| `GET` | `/api/v1/developers/search?skill={skill}` | Case-insensitive skill search | `200 OK` (empty list if none) | `400` |

### Project Module (`/api/v1/projects`)
| Method | Path | Description | Success | Error Codes |
|---|---|---|---|---|
| `POST` | `/api/v1/projects` | Create a project (registers owner as `OWNER` member) | `201 Created` | `400`, `404` (unknown `ownerId`), `409` (duplicate title for owner) |
| `GET` | `/api/v1/projects` | List all projects | `200 OK` | — |
| `GET` | `/api/v1/projects/{id}` | Retrieve project by ID | `200 OK` | `404` |
| `PUT` | `/api/v1/projects/{id}` | Full update of project | `200 OK` | `400`, `404`, `409` |
| `PATCH` | `/api/v1/projects/{id}` | Partial update of project | `200 OK` | `400`, `404`, `409` |
| `GET` | `/api/v1/projects/search?skill={skill}` | Case-insensitive tech-stack search | `200 OK` (empty list if none) | `400` |
| `GET` | `/api/v1/projects/developers/{id}` | All distinct projects owned by or enrolled in by developer | `200 OK` | `404` (unknown developer) |

---

## 3. DTO Contracts & Update Semantics

Entities (`Developer`, `Project`, `Skill`, `ProjectMember`) are never accepted or returned directly at controller boundaries. Server-controlled fields (`id`, `createdAt`, `updatedAt`, `activeProjectCount`, `memberCount`) are excluded from request DTOs and preserved on updates.

### Developer DTOs
- **Create (`CreateDeveloperRequestDTO`) / Full Update (`UpdateDeveloperRequestDTO`):**
  - `name` (required, 2–100 chars)
  - `email` (required, valid email, unique, normalized to lowercase)
  - `phoneNumber` (required, E.164 format e.g. `+919876543210`, unique)
  - `bio` (required, up to 2000 chars)
  - `yearsOfExperience` (required, 0–60)
  - `githubUrl` (optional, valid URL)
  - `linkedInUrl` (optional, valid URL)
  - `skills` (optional `List<String>` of skill names; resolved case-insensitively via `SkillRepository`, creating new skills on demand)
- **Partial Update (`PatchDeveloperRequestDTO`):** All fields optional.
- **Response (`DeveloperResponseDTO`):**
  - `id`, `name`, `email`, `phoneNumber`, `bio`, `yearsOfExperience`, `githubUrl`, `linkedInUrl`, `skills` (`List<String>` sorted names), `activeProjectCount` (computed), `createdAt`, `updatedAt`.
  - List endpoint wraps items in `PageResponseDTO<DeveloperResponseDTO>`.

### Project DTOs
- **Create (`CreateProjectRequestDTO`):**
  - `title` (required, up to 255 chars; unique per owner case-insensitively)
  - `description` (required, up to 2000 chars)
  - `githubUrl` (optional, valid URL)
  - `ownerId` (required `Long`, resolved via `DeveloperRepository`)
  - `techStack` (optional `List<String>` of skill names)
- **Full Update (`UpdateProjectRequestDTO`):**
  - `title`, `description`, `githubUrl`, `techStack`. (`ownerId` is intentionally excluded because ownership is fixed at creation.)
- **Partial Update (`PatchProjectRequestDTO`):** All fields optional (`title`, `description`, `githubUrl`, `techStack`).
- **Response (`ProjectResponseDTO`):**
  - `id`, `title`, `description`, `githubUrl`, `techStack` (`List<String>`), `owner` (bounded `DeveloperSummaryDTO` containing only `id`, `name`, `email`), `memberCount`, `createdAt`.

### PUT vs PATCH & Explicit `null` Handling
- **`PUT` (Full Replacement):** Every editable field is replaced. Required fields must be supplied; omitting optional fields (`githubUrl`, `linkedInUrl`) clears them to `null`; omitting `skills` / `techStack` clears the collection to `[]`.
- **`PATCH` (Partial Update):**
  - **Omitted fields and explicit `null` values** are treated identically and leave the existing database value **unchanged**.
  - **Required fields** (`name`, `email`, `phoneNumber`, `bio`, `title`, `description`) cannot be cleared; sending a blank string returns `400 Bad Request`.
  - **Optional URL fields** (`githubUrl`, `linkedInUrl`) can be explicitly cleared by sending an empty string `""`.
  - **Skill lists** (`skills`, `techStack`): `null` or omitted = unchanged; `[]` = clear all; non-empty list = replace with resolved skills.

---

## 4. Key Starter Fixes Included
- Fixed invalid `@ManyToMany` annotations on single-valued fields in `ProjectMember` (`developer`, `project`) to `@ManyToOne`.
- Fixed broken JPQL in `DeveloperRepository` (`LOWER(s)` -> `LOWER(s.name)`) and added `ProjectRepository` and `SkillRepository` with `DISTINCT` collection joins to avoid duplicate rows.
- Fixed `Developer.getActiveProjectCount()` null-safety for newly created entities and `Project.setTechStack(...)` so replacements clear previous skills instead of appending.
- Removed hardcoded PostgreSQL credentials from `application.properties` and switched to environment variables.
- Completed `GlobalExceptionHandler` to populate validation field errors and map `ResourceNotFoundException` (`404`), `DuplicateResourceException` (`409`), `IllegalArgumentException` (`400`), and `BusinessRuleViolationException` (`422`).

---

## 5. Verification Performed
1. **Automated Integration Tests (`./mvnw test`):** 6/6 tests pass in `DevConnectApplicationTests` and `DevConnectApiIntegrationTests`, covering:
   - Create, retrieve by ID, list all (paginated for developers, list for projects), full update (`PUT`), and partial update (`PATCH` confirming untouched fields remain unchanged and explicit `null` is ignored).
   - Matching and non-matching case-insensitive skill searches for both developers and projects.
   - Projects-by-developer lookup (verifying no duplicate projects when owner is also registered in `project_members`, empty list for developer with no projects, `404` for unknown developer).
   - Duplicate/conflict checks (`409` on duplicate email/phone or duplicate project title per owner) and unknown IDs (`404`).
   - DTO contract verification (no entity graphs or recursive fields in JSON responses).
2. **Live Persistence Across Restart (`h2` file-based profile):**
   - Created a developer and project, patched the developer via HTTP, restarted the Spring Boot application, and confirmed all records and patched values persisted cleanly across the restart.
3. **Postman Collection:**
   - Included in [`postman/DevConnect-Lab01.postman_collection.json`](postman/DevConnect-Lab01.postman_collection.json) with automated test scripts covering all endpoints and edge cases.

### Incomplete Work / Notes
- All required Developer and Project endpoints, DTOs, mappers, services, repositories, tests, and Postman collection are complete.
- Local PostgreSQL was not installed on the verification machine, so live restart verification was run using the file-based H2 profile in PostgreSQL compatibility mode (`MODE=PostgreSQL`). The default configuration targets PostgreSQL (`jdbc:postgresql://localhost:5432/devconnecta`) via environment variables.
