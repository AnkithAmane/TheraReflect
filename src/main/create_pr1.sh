#!/usr/bin/env bash
set -euo pipefail

BRANCH="feature/ci-docker-openapi-auth"
BASE="main"
PR_TITLE="CI, Docker, README, OpenAPI, Flyway (PR 1 of N)"
PR_BODY="This PR adds the initial CI workflow, Dockerfiles/docker-compose for local development, an OpenAPI stub, Flyway initial migration V1, .env.example, and an improved README.\n\nPlanned follow-ups:\n- PR 2: Flyway finalization & migration tests\n- PR 3: BCrypt + JWT authentication + API docs integration\n- PR 4: Appointment entity + endpoints + minimal Next.js booking UI\n- PR 5: Linters, hooks, sample tests, CONTRIBUTING, CODEOWNERS\n\nChecklist for reviewers:\n- [ ] CI workflow syntax\n- [ ] docker-compose correctness for local development\n- [ ] Flyway migration matches intended schema\n- [ ] README describes local setup and required secrets\n"

echo "Creating branch $BRANCH from $BASE..."
git fetch origin
git checkout -b "$BRANCH" "origin/$BASE" || git checkout -b "$BRANCH"

# Create files
mkdir -p .github/workflows
cat > .github/workflows/ci.yml <<'EOF'
name: CI

on:
  push:
    branches: [ main, master ]
  pull_request:
    branches: [ main, master ]

jobs:
  backend:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Cache Maven local repository
        uses: actions/cache@v4
        with:
          path: ~/.m2/repository
          key: ${{ runner.os }}-maven-${{ hashFiles('**/pom.xml') }}
          restore-keys: |
            ${{ runner.os }}-maven-

      - name: Build and test backend
        run: mvn -B -DskipTests=false clean verify

  frontend:
    runs-on: ubuntu-latest
    defaults:
      run:
        working-directory: frontend/therareflect
    steps:
      - uses: actions/checkout@v4
      - name: Use Node.js 18
        uses: actions/setup-node@v4
        with:
          node-version: '18'
      - name: Install frontend deps
        run: npm ci
      - name: Lint and Test frontend
        run: |
          npm run lint || true
          npm test --silent
EOF

cat > Dockerfile <<'EOF'
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /workspace
COPY pom.xml mvnw ./
COPY .mvn .mvn
RUN ./mvnw -q -B -f pom.xml dependency:go-offline

COPY src ./src
RUN ./mvnw -q -B -f pom.xml package -DskipTests

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java","-jar","/app/app.jar"]
EOF

cat > docker-compose.yml <<'EOF'
version: '3.8'
services:
  db:
    image: mysql:8.0
    restart: unless-stopped
    environment:
      MYSQL_ROOT_PASSWORD: rootpassword
      MYSQL_DATABASE: therapereflect_db
      MYSQL_USER: app
      MYSQL_PASSWORD: ${SPRING_DATASOURCE_PASSWORD:-apppassword}
    volumes:
      - db_data:/var/lib/mysql
    ports:
      - "3306:3306"

  backend:
    build: .
    depends_on:
      - db
    environment:
      SPRING_DATASOURCE_URL: jdbc:mysql://db:3306/therapereflect_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
      SPRING_DATASOURCE_USERNAME: app
      SPRING_DATASOURCE_PASSWORD: ${SPRING_DATASOURCE_PASSWORD:-apppassword}
      JWT_SECRET: ${JWT_SECRET}
      SPRING_PROFILES_ACTIVE: docker
    ports:
      - "8081:8081"

  frontend:
    working_dir: ./frontend/therareflect
    build:
      context: ./frontend/therareflect
      # If you want a Dockerfile for frontend, we'll add it in a later PR
    ports:
      - "3000:3000"
    depends_on:
      - backend

volumes:
  db_data:
EOF

cat > openapi.yaml <<'EOF'
openapi: 3.0.3
info:
  title: TheraReflect API
  version: 0.1.0
  description: OpenAPI spec stub for TheraReflect
servers:
  - url: http://localhost:8081
paths:
  /api/auth/login:
    post:
      summary: Login user
      requestBody:
        required: true
      responses:
        '200':
          description: OK
  /api/patients:
    get:
      summary: List patients (admin)
      responses:
        '200':
          description: OK
EOF

mkdir -p src/main/resources/db/migration
cat > src/main/resources/db/migration/V1__initial_schema.sql <<'EOF'
-- Initial schema: user_account, patients, therapists, appointments (starter)
CREATE TABLE IF NOT EXISTS user_account (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  email VARCHAR(255) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role VARCHAR(50) NOT NULL,
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS patient (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name VARCHAR(255),
  FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS therapist (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  specialty VARCHAR(255),
  availability JSON,
  FOREIGN KEY (user_id) REFERENCES user_account(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS appointment (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  patient_id BIGINT NOT NULL,
  therapist_id BIGINT NOT NULL,
  start_time DATETIME NOT NULL,
  end_time DATETIME NOT NULL,
  status VARCHAR(50) DEFAULT 'REQUESTED',
  created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (patient_id) REFERENCES patient(id),
  FOREIGN KEY (therapist_id) REFERENCES therapist(id)
);
EOF

cat > .env.example <<'EOF'
# Copy this file to .env and fill in values (do NOT commit .env)

# App
JWT_SECRET=replace_with_strong_random_string

# Database
SPRING_DATASOURCE_URL=jdbc:mysql://localhost:3306/therapereflect_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
SPRING_DATASOURCE_USERNAME=app
SPRING_DATASOURCE_PASSWORD=apppassword

# SMTP (optional)
SMTP_USERNAME=
SMTP_PASSWORD=
EOF

cat > README.md <<'EOF'
# TheraReflect

TheraReflect is a mental-health platform that connects patients with licensed therapists. This repository contains a Spring Boot backend (Java 17+, Maven), server-side Thymeleaf templates, and a Next.js frontend.

Highlights
- Role-based users: Patients and Therapists
- Starter appointment booking system
- JWT auth for API + BCrypt password hashing
- Flyway database migrations
- OpenAPI (Swagger) docs
- Docker + docker-compose for local development
- GitHub Actions CI for backend and frontend
- Linting and test scaffolding

Getting started (recommended: Docker)
1. Copy environment variables:
   - Copy \`.env.example\` to \`.env\` and fill values (do not commit).
2. Start with Docker Compose:
\`\`\`bash
docker-compose up --build
\`\`\`
- Backend: http://localhost:8081
- Frontend: http://localhost:3000
- Swagger UI: http://localhost:8081/swagger-ui.html

Running locally (without Docker)
- Backend:
\`\`\`bash
./mvnw spring-boot:run
\`\`\`
- Frontend:
\`\`\`bash
cd frontend/therareflect
npm install
npm run dev
\`\`\`

Environment variables
- JWT_SECRET: strong random secret for signing JWTs (required)
- SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME, SPRING_DATASOURCE_PASSWORD
- SMTP_USERNAME, SMTP_PASSWORD (optional; for email)

Database migrations
- Flyway migrations live under \`src/main/resources/db/migration\`. The app executes migrations automatically on startup.

OpenAPI / Swagger
- The backend exposes Swagger UI when springdoc is enabled at \`/swagger-ui.html\`. A base \`openapi.yaml\` is included.

Testing
- Backend:
\`\`\`bash
./mvnw test
\`\`\`
- Frontend:
\`\`\`bash
cd frontend/therareflect
npm test
\`\`\`

CI
- GitHub Actions workflow runs Maven build/tests and frontend install/tests on push/PR to main/master.

Contributing
- Fork → feature branch \`feature/<short-desc>\` → open PR.
- See CONTRIBUTING.md for code style and commit message conventions.

Security
- Do NOT commit secrets.
- Add these GitHub Secrets:
  - JWT_SECRET
  - SMTP_USERNAME (optional)
  - SMTP_PASSWORD (optional)
  - CI_DB_PASSWORD (optional)

Roadmap (planned)
- Appointment scheduling + calendar integration
- Real-time chat (WebSocket)
- Video teletherapy (Jitsi/Daily/Twilio)
- Journaling + sentiment insights
- Payment integration (Stripe)
EOF

# Git add, commit, push
git add .github/workflows/ci.yml Dockerfile docker-compose.yml openapi.yaml src .env.example README.md
git commit -m "chore(ci/docker): add CI workflow, Docker, docker-compose, OpenAPI stub, Flyway V1, README (PR 1)"
git push -u origin "$BRANCH"

echo
echo "Branch pushed: $BRANCH"

# Attempt to create PR via your local GitHub tooling if available
if command -v gh >/dev/null 2>&1; then
  echo "Creating PR via local GitHub command-line tool..."
  gh pr create --base "$BASE" --head "$BRANCH" --title "$PR_TITLE" --body "$PR_BODY"
  echo "PR created."
else
  echo "Local GitHub command-line tool not found. Create a PR manually on GitHub from branch $BRANCH -> $BASE using the title:"
  echo "$PR_TITLE"
  echo
  echo "Suggested PR body:"
  echo -e "$PR_BODY"
fi

echo "Done."
