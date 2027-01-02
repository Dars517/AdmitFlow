# AdmitFlow Backend – Local Setup & Testing

## Prerequisites

- Java 21 (`JAVA_HOME` pointing to JDK 21)
- Maven 3.9+ (or `./mvnw.cmd` / `./mvnw`)
- Docker Desktop running

## Local Database Setup

1. Copy `.env.example` to `.env` in the repository root and set a local-only password (keep `POSTGRES_DB=admitflow_db` and `POSTGRES_USER=admitflow_user` to match the `docker-compose.yml` healthcheck):

   ```powershell
   Copy-Item .env.example .env
   ```

   > `.env` is ignored by Git (`.gitignore`). Never commit real credentials or secrets.

2. Start PostgreSQL 18:

   ```powershell
   docker compose up -d
   docker compose ps
   ```

## Running Tests

Run the full backend test suite from the repository root (Flyway migrations `V1`–`V8` run automatically):

```powershell
mvn -f backend/pom.xml clean test
```

Run only the Testcontainers integration tests (uses an isolated `postgres:18-alpine` container):

```powershell
mvn -f backend/pom.xml test "-Dtest=ConcurrentAllocationApprovalTest,PersonalDataLoggingTest"
```

## Notes on Test Timezone Configuration

On Windows machines in the India timezone, Java 21 reports the legacy IANA alias `Asia/Calcutta`, which PostgreSQL 18 (Debian 13) rejects with:

`FATAL: invalid value for parameter "TimeZone": "Asia/Calcutta"`

`maven-surefire-plugin` in `backend/pom.xml` sets `<user.timezone>UTC</user.timezone>` via `<systemPropertyVariables>` for forked test JVMs only. This keeps production timezone behaviour unchanged and avoids overriding custom JVM `<argLine>` settings.
