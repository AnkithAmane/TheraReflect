# TheraReflect

TheraReflect is a mental-health platform connecting patients with licensed therapists. This repo has a Spring Boot backend (Java 17+, Maven), server-side Thymeleaf templates, and a Next.js frontend.

Key improvements added on branch 'final-feature-branch':
- GitHub Actions CI workflow (build & tests for backend and frontend)
- Dockerfile + docker-compose to run MySQL, backend, and frontend locally
- Flyway initial migration (V1) for database schema
- OpenAPI stub (openapi.yaml)
- .env.example and a clear README to run the project locally

Quickstart (recommended: Docker)
1. Copy env file:
   cp .env.example .env
   Fill JWT_SECRET and any DB overrides.

2. Start services:
   docker-compose up --build

Endpoints
- Backend (Spring Boot): http://localhost:8081
- Frontend (Next.js): http://localhost:3000
- Swagger/OpenAPI (when enabled): http://localhost:8081/swagger-ui.html

Running locally without Docker
- Backend:
  ./mvnw spring-boot:run
- Frontend:
  cd frontend/therareflect
  npm install
  npm run dev

Next recommended enhancements (not included in this commit)
- Replace custom SHA-256 password hashing with BCrypt and migrate existing users
- Add JWT-based API auth (secure REST endpoints used by the Next frontend)
- Add appointment booking UI + calendar integration
- Add real-time chat (WebSockets) and an optional video integration
- Add ESLint/Prettier, Spotless, Husky pre-commit hooks, and unit/integration tests
- Add CONTRIBUTING.md, CODEOWNERS, and PR/issue templates

Security notes
- Do not commit secrets. Use repository secrets for CI (JWT_SECRET).
- Make sure to enable HTTPS in production and secure DB credentials.

If you want I will:
- Implement BCrypt & JWT auth + API docs on a follow-up PR
- Add appointment endpoints and minimal booking UI
- Add linters and test scaffolding

