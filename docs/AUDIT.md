# Static Audit — AutoLink (summary)

Quick findings from a static scan of the repository:

- Backend:
  - Project builds with Maven (`backend/pom.xml`) but no Maven wrapper (`mvnw`) provided. Local `mvn` is required to run the backend.
  - `GlobalExceptionHandler` exists for central error mapping — good practice.
  - Authentication endpoints are present (`AuthController`) but no visible JWT/session handling in scanned DTOs; review for secure token usage and session expiration.
  - Input DTOs exist but verify server-side validation annotations (`@Valid`, `@NotNull`, `@Size`) are applied where appropriate.
  - Database access uses Spring Data repositories. Confirm prepared statements / parameter binding to avoid SQL injection (JPA typically safe).

- Frontend:
  - Dev server starts at `http://localhost:5173/` and `frontend/src/api/axios.js` points to `http://localhost:8080/api`.
  - `frontend/src/components/` is empty — UI is currently page-centric; consider extracting reusable components (Buttons, Forms, Map, ListItem).
  - `npm install` reported 2 vulnerabilities (1 moderate, 1 high). Recommend `npm audit` and targeted fixes.

- DB / Schema:
  - `database/schema.sql` is present and useful for local DB setup.

Immediate blockers and recommendations:

- Blocker: Backend cannot be started because `mvn` is not available in the environment. Options:
  1. Install Maven on the machine (preferred), then run `mvn -f backend/pom.xml spring-boot:run`.
  2. Add a Maven wrapper (`mvn -N io.takari:maven:wrapper`) to the backend, commit `mvnw` files, then run via `./mvnw spring-boot:run`.

- Recommendations:
  - Add server-side validation (`@Valid`) to controller methods that accept DTOs.
  - Use JWT or secure session tokens for passenger/driver auth and document token lifecycle.
  - Create reusable UI components in `frontend/src/components/` to match mobile-first UI requirements.
  - Fix `npm audit` vulnerabilities and pin critical dependency versions.
  - Add a README with local run instructions (DB setup, MySQL credentials, backend run commands).
