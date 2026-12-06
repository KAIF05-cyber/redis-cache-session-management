# redis-cache-service

Spring Boot backend portfolio project showing product CRUD APIs backed by MySQL, Redis cache-aside reads, JWT authentication, role-based authorization, validation, global exception handling, tests, and Docker support.

## Architecture

Requests enter through controllers, move through service classes, and persist through Spring Data JPA repositories into MySQL.

Product reads use a cache-aside flow:

1. `ProductService` asks `CacheService` for `product:{id}`.
2. If Redis has the value, the API returns it and logs a cache hit.
3. If Redis misses, `ProductService` loads from MySQL.
4. The loaded product is stored in Redis with a configurable TTL.
5. The response is returned to the client.

MySQL remains the source of truth. Create and update operations write to MySQL and refresh Redis. Delete operations remove the MySQL row and evict the Redis key.

## Redis

Redis is used for:

- Product cache entries with keys like `product:1`
- Active JWT sessions with keys like `auth:token:{jwt}`

TTL is configured with:

```properties
PRODUCT_CACHE_TTL_SECONDS=300
JWT_EXPIRATION_MS=3600000
```

Cache hit/miss and invalidation messages are logged by `CacheService`.

## Authentication

Endpoints:

- `POST /api/auth/register`
- `POST /api/auth/login`
- `POST /api/auth/logout` (authenticated — revokes the JWT session stored in Redis, so the same token cannot be used again; returns 204 No Content)

Passwords are hashed with BCrypt. Login returns a JWT. The token is also stored in Redis until it expires, so the service can check that a presented JWT is still active.

Roles:

- `USER`
- `ADMIN`

Public product reads are allowed. Product create, update, and delete require an authenticated `ADMIN`. Public registration defaults to `USER`; set `ALLOW_ADMIN_REGISTRATION=true` only for local/demo setup when you need to create an admin through the API.

## API Endpoints

| Method | Path | Access | Description |
| --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | Register a user |
| POST | `/api/auth/login` | Public | Login and receive JWT |
| POST | `/api/auth/logout` | Authenticated | Logout, revoke the JWT session in Redis |
| GET | `/api/products` | Public | List products |
| GET | `/api/products/{id}` | Public | Get product by id using Redis cache-aside |
| POST | `/api/products` | ADMIN | Create product |
| PUT | `/api/products/{id}` | ADMIN | Update product and refresh cache |
| DELETE | `/api/products/{id}` | ADMIN | Delete product and evict cache |

## Database Structure

`products`

- `id`
- `name`
- `description`
- `price`
- `category`
- `stock`
- `created_at`
- `updated_at`

`users`

- `id`
- `username`
- `email`
- `password`
- `role`
- `created_at`

## Configuration

Use environment variables rather than hardcoding real credentials:

```properties
DB_URL=jdbc:mysql://localhost:3306/redis_cache_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
DB_USERNAME=root
DB_PASSWORD=password
REDIS_HOST=localhost
REDIS_PORT=6379
JWT_SECRET=change-this-to-a-long-random-secret
JWT_EXPIRATION_MS=3600000
PRODUCT_CACHE_TTL_SECONDS=300
ALLOW_ADMIN_REGISTRATION=false
```

The app also accepts the older `MYSQL_URL`, `MYSQL_USERNAME`, and `MYSQL_PASSWORD` names for compatibility.

`JWT_SECRET` must be at least 32 characters for the configured HMAC signing.

## Run Locally on Windows

The application uses `redis_cache_db` and creates or updates the `products` and `users` tables on startup with Hibernate's `update` mode. This preserves existing rows; it does not drop or reset tables. Back up the database before applying schema changes in a non-development environment. For a reviewed production schema migration, use a migration tool rather than relying on automatic updates.

1. Start MySQL from an elevated PowerShell window if the service account needs administrative rights:

   ```powershell
   Start-Service MySQL80
   Get-Service MySQL80
   Test-NetConnection localhost -Port 3306
   ```

   Create the database if it does not already exist, using an account authorized to create it:

   ```sql
   CREATE DATABASE IF NOT EXISTS redis_cache_db;
   ```

   Existing databases and tables are retained. The MySQL account used by the app needs access to `redis_cache_db` and permission to create/alter the two application tables on first startup.

2. Install and start a Redis server compatible with Redis 7, or use Docker Desktop and run `docker compose up -d redis`. Confirm it responds with `redis-cli -h localhost -p 6379 ping` (expected: `PONG`). Docker Desktop is optional and is not required by the app if MySQL and Redis are installed as local services.

3. In PowerShell, provide the MySQL password without saving it in source control, then run the app:

   ```powershell
   $secure = Read-Host 'MySQL password' -AsSecureString
   $env:MYSQL_PASSWORD = [System.Net.NetworkCredential]::new('', $secure).Password
   $env:REDIS_HOST = 'localhost'
   $env:REDIS_PORT = '6379'
   $env:JWT_SECRET = [guid]::NewGuid().ToString('N') + [guid]::NewGuid().ToString('N')
   mvn spring-boot:run
   ```

   Set `MYSQL_USERNAME` if the account is not `root`. `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` take precedence over the legacy `MYSQL_*` variables. The password has no insecure default; set one of these variables. `JPA_DDL_AUTO=update` is the local default.

Run tests:

```bash
mvn test
```

## Run Locally on Linux

The application uses `redis_cache_db` and creates or updates the `products` and `users` tables on startup with Hibernate's `update` mode.

1. Install and start MySQL 8 and Redis 7 (Ubuntu example):

   ```bash
   sudo apt-get install -y mysql-server redis-server
   sudo service mysql start
   redis-server --port 6379 --bind 127.0.0.1 --daemonize yes
   redis-cli ping   # expected: PONG
   ```

   Create the database and an app user (MySQL `root` uses socket auth on a fresh Ubuntu install, so the app needs its own user for TCP login):

   ```sql
   CREATE DATABASE IF NOT EXISTS redis_cache_db;
   CREATE USER IF NOT EXISTS 'kaifapp'@'localhost' IDENTIFIED BY 'kaifapp_local';
   GRANT ALL PRIVILEGES ON redis_cache_db.* TO 'kaifapp'@'localhost';
   ```

2. Set the environment variables (use your own password and a long random JWT secret, at least 32 characters) and run:

   ```bash
   export DB_URL='jdbc:mysql://localhost:3306/redis_cache_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
   export DB_USERNAME=kaifapp
   export DB_PASSWORD=kaifapp_local
   export REDIS_HOST=localhost
   export REDIS_PORT=6379
   export JWT_SECRET='<long-random-secret>'
   export ALLOW_ADMIN_REGISTRATION=true
   mvn spring-boot:run
   ```

   Set `ALLOW_ADMIN_REGISTRATION=true` only for local/demo setup when you need to create an admin through the API. `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` take precedence over the legacy `MYSQL_*` variables.

   Note: in sandboxed environments that redirect Java's IPv6-mapped localhost connections through an egress proxy, start the JVM with `-Djava.net.preferIPv4Stack=true` (for example `java -Djava.net.preferIPv4Stack=true -jar target/redis-cache-service-0.0.1-SNAPSHOT.jar`). Without it, the MySQL driver can fail at connect time with `PacketTooBigException: Packet for query is too large (7566701 > 65535)`.

## Run With Docker

```bash
docker compose up --build
```

This starts (Docker Desktop with Linux containers must be installed and running):

- Spring Boot app on `8080`
- MySQL on `3306`
- Redis on `6379`

## Example Requests

Register an admin:

```bash
curl -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","email":"admin@example.com","password":"secret123","role":"ADMIN"}'
```

For this request to create an admin, run locally with `ALLOW_ADMIN_REGISTRATION=true`. Without it, the user is safely registered as `USER`.

Login:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"secret123"}'
```

Create a product:

```bash
curl -X POST http://localhost:8080/api/products \
  -H "Content-Type: application/json" \
  -H "Authorization: Bearer <token>" \
  -d '{"name":"Keyboard","description":"Mechanical keyboard","price":2499,"category":"Accessories","stock":10}'
```

Read a product twice:

```bash
curl http://localhost:8080/api/products/1
curl http://localhost:8080/api/products/1
```

The first request should log a Redis cache miss and MySQL fallback. The second request should log a Redis cache hit until the TTL expires or the product is updated/deleted.

Logout (revokes the session, the token stops working):

```bash
curl -X POST http://localhost:8080/api/auth/logout \
  -H "Authorization: Bearer <token>"
```

Expected: `204 No Content`. A later request with the same token is rejected with `403 Forbidden`, and the `auth:token:{jwt}` key is gone from Redis.

## Verified — measured 2026-12-05

Live run on Ubuntu 24.04 with MySQL 8.0.46, Redis 7.0.15, Temurin JDK 25, Spring Boot 3.5.16:

- Tests: 18 run, 0 failures — 1 context test, 2 logout controller tests, 1 auth service test, 4 cache service tests, 6 product service tests, 4 session service tests (`mvn test`).
- Endpoints: 8 — 3 auth (register, login, logout) and 5 product (list, get, create, update, delete).
- App startup: 16.7 seconds; repackaged jar 67 MB.
- Product cache TTL: 300 seconds (confirmed with `TTL product:1` = 300). JWT expiry: 3600000 ms (1 hour, confirmed in the login response).
- Cache read latency, measured with curl against the live app: cache HIT about 7–10 ms (5 samples: 7.3, 7.5, 9.3, 8.1, 8.1 ms, average about 8 ms); cache MISS (key deleted from Redis, MySQL fallback) about 35 ms.
- Logout verified live: `POST /api/auth/logout` returned 204, the Redis session key was removed, and a later create with the same token returned 403. Logout without a token returned 403.
- Update refreshes the cache and delete evicts it (verified: `PUT` returned 200 with the new values, `DELETE` returned 204, the Redis key was gone, and `GET` after delete returned 404).
