# Runtime Validation Report

**Generated**: 2026-10-13
**Target**: `C:\Users\LENOVO\redis-cache-service`

## Summary

| Step | Status | Exit Code | Details |
|------|--------|-----------|---------|
| Java 25 configuration | Partial | 0 | `JAVA_HOME` and Maven use JDK 25.0.2; `java` resolved from PATH is JDK 17.0.15. |
| Build and tests | PASS | 0 | Re-ran `mvn clean verify` with Java 25.0.2; 15 tests passed, 0 failed, 0 skipped. |
| Startup | FAIL | 1 | Reproduced `mvn spring-boot:run`. Earliest actionable failure: Hikari cannot connect to `localhost:3306`; deepest cause is `java.net.ConnectException: Connection refused`. |
| Docker Compose | UNVERIFIED | n/a | Docker and Docker Compose are not installed, so the compose configuration could not be parsed by Compose or started. |
| API / real-infrastructure verification | UNVERIFIED | n/a | No HTTP endpoints were exercised against a running application backed by MySQL and Redis. |

**Overall**: PARTIAL — build and existing tests pass; live startup and API behavior are blocked by unavailable services.

## Startup diagnosis

The failure chain in the captured `mvn spring-boot:run` log is:

1. `org.hibernate.exception.JDBCConnectionException`: unable to obtain an isolated JDBC connection (`SQLState: 08S01`, “Communications link failure”).
2. `com.mysql.cj.jdbc.exceptions.CommunicationsException`: MySQL connection failed.
3. `java.net.ConnectException: Connection refused: getsockopt`.

Hibernate then reports it cannot determine the dialect because JDBC metadata is unavailable. The subsequent `UnsatisfiedDependencyException` for the JWT filter and user repository is a consequence of JPA failing to initialize, not an independent bean-wiring defect.

The application defaults to MySQL at `localhost:3306` and Redis at `localhost:6379`. Neither port is listening. `DB_URL`, `MYSQL_URL`, `DB_USERNAME`, `MYSQL_USERNAME`, `DB_PASSWORD`, `MYSQL_PASSWORD`, `REDIS_HOST`, `REDIS_PORT`, `SERVER_PORT`, and `JWT_SECRET` are not set in the `mvn` process environment. The `.env` file has the Compose variable names `MYSQL_ROOT_PASSWORD` and `JWT_SECRET`, but Spring Boot does not automatically load `.env`; those credentials are not automatically passed to `mvn spring-boot:run`.

No source-code change is indicated by this exception. Port 8080 is free. The captured log contains no Redis connection, serialization, or bean-creation error preceding the MySQL connection refusal. MySQL credentials cannot be diagnosed until the server accepts a connection.

## Environment

- Java on PATH: OpenJDK 17.0.15
- `JAVA_HOME` / Maven runtime: Microsoft OpenJDK 25.0.2
- Maven: 3.10.0-rc-1
- Docker / Docker Compose: unavailable
- MySQL: `localhost:3306` refused connections; installed Windows service `MySQL80` is stopped and could not be started (`Cannot open MySQL80 service`).
- Redis: `localhost:6379` refused connections; no Redis executable or service was found.
- Node.js: v23.5.0. The project is a REST API without a browser UI; browser E2E was not applicable.

## Test Evidence

The repeated `mvn clean verify` completed with `BUILD SUCCESS` and exit code 0 in 12.350 seconds:

| Test class | Tests | Passed | Failed | Skipped |
|------------|-------|--------|--------|---------|
| `RedisCacheServiceApplicationTests` | 1 | 1 | 0 | 0 |
| `CacheServiceTest` | 4 | 4 | 0 | 0 |
| `ProductServiceTest` | 6 | 6 | 0 | 0 |
| `SessionServiceTest` | 4 | 4 | 0 | 0 |
| **Total** | **15** | **15** | **0** | **0** |

These are unit/context tests. The context test uses H2 and a mocked Redis template; the service tests also mock their dependencies. They do not verify live MySQL persistence, a real Redis cache hit/miss or eviction, or HTTP controller behavior. No tests were added because the required real services are unavailable and replacing those checks with mocks would not verify the requested behavior.

## API and behavior coverage

Controller routes discovered in source:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `GET /api/products`
- `GET /api/products/{id}`
- `POST /api/products`
- `PUT /api/products/{id}`
- `DELETE /api/products/{id}`

None were exercised over HTTP. Product mutations require an ADMIN role; product reads and authentication routes are public. Validation and error-handler responses were not checked over HTTP.

## Configuration change

`docker-compose.yml` was corrected to nest the app environment and ports under the app service and to require `MYSQL_ROOT_PASSWORD` rather than embedding a literal MySQL password. The existing `.env` file contents were not read. Docker Compose is unavailable, so the edited file still needs validation with `docker compose config` before startup.

## Next steps

Docker Desktop and its Linux container engine must be installed and running before using the existing Compose setup. From the repository root, start the project dependencies:

```powershell
docker info
docker compose config --quiet
docker compose up -d mysql redis
docker compose ps
```

To run Spring Boot on the host, set `MYSQL_PASSWORD` in the current PowerShell process to the same secret as `MYSQL_ROOT_PASSWORD` in `.env` (do not paste it into source files or commit it), then run:

```powershell
$env:MYSQL_PASSWORD = '<the existing MYSQL_ROOT_PASSWORD value>'
$env:JAVA_HOME = "$HOME\.jdks\jdk-25.0.2"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
mvn spring-boot:run
```

Alternatively, start the complete Compose stack with `docker compose up --build -d`, which passes the Compose secrets to the app container. Neither startup path could be completed in this environment because Docker is unavailable and the installed `MySQL80` service is stopped and could not be started from this session.
