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
