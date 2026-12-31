# hiip
A simple universal data storage.

## Overview

Hiip is a Spring Boot application that provides a REST API for storing data with tags. Each user can store, search, and manage their own data with tag-based search functionality.

## Features

- **REST API** for data storage with tags
- **Tag-based search** - search data by one or multiple tags
- **Soft delete** - data is hidden, not permanently removed
- **Flat structure** - no hierarchy between data entries
- **Authentication** - user-based data ownership with JWT tokens
- **H2 Database** - in-memory database for data storage
- **Password Security** - comprehensive password security features
- **Account Protection** - account lockout and brute force protection

### Security Features

- **Password Strength Validation**: Enforces strong passwords with configurable rules
- **Password History**: Prevents password reuse (tracks last 5 passwords by default)
- **Account Lockout**: Automatic account lockout after failed login attempts
- **Password Reset**: Secure token-based password reset workflow
- **Brute Force Protection**: Configurable failed attempt limits and lockout duration

## Getting Started

### Prerequisites

- Java 17 or higher
- Maven 3.6+

### Building the Application

```bash
mvn clean package
```

### Running the Application

```bash
java -jar target/data-storage-1.0.0.jar
```

The application will start on `http://localhost:8080`.

### Default Admin User

An admin user is created automatically with credentials configured in `application.properties`:
- Username: `hiipa` (configurable via `hiip.admin.username`)
- Password: `hiipa` (configurable via `hiip.admin.password`)
- Email: `admin@example.com` (configurable via `hiip.admin.email`)

Default values are used if not specified in configuration.

**Admin Reset on Startup**: By default, the admin user credentials are reset on every application startup to prevent being locked out of the application (`hiip.admin.reset-on-startup=true`). This ensures that even if the admin password is changed or the admin user is deactivated, you can always regain access by restarting the application. Set this to `false` in production if you want to preserve admin user changes across restarts.

## API Endpoints

All endpoints require JWT authentication (except authentication endpoints). 

### Authentication

The API uses JWT (JSON Web Token) for authentication. First obtain a token by logging in, then include it in the Authorization header for subsequent requests.

#### Login

```bash
POST /api/v1/auth/login
Content-Type: application/json

{
  "username": "hiipa",
  "password": "hiipa"
}
```

Response:
```json
{
  "accessToken": "eyJhbGciOiJIUzUxMiJ9...",
  "refreshToken": "eyJhbGciOiJIUzUxMiJ9...",
  "tokenType": "Bearer",
  "expiresIn": 86400,
  "username": "hiipa"
}
```

Example:
```bash
curl -X POST http://localhost:8080/api/v1/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"hiipa","password":"hiipa"}'
```

#### Refresh Token

```bash
POST /api/v1/auth/refresh
Content-Type: application/json

{
  "refreshToken": "your-refresh-token-here"
}
```

#### Logout

```bash
POST /api/v1/auth/logout
Authorization: Bearer <your-jwt-token>
```

#### Password Reset

The API provides a secure password reset workflow using tokens:

##### Request Password Reset

```bash
POST /api/v1/auth/password-reset/request
Content-Type: application/json

{
  "usernameOrEmail": "hiipa"
}
```

This will generate a password reset token and send it via email (in development, the token is returned in the response).

Example:
```bash
curl -X POST http://localhost:8080/api/v1/auth/password-reset/request \
  -H "Content-Type: application/json" \
  -d '{"usernameOrEmail":"hiipa"}'
```

##### Validate Reset Token

Before showing the password reset form, validate that the token is still valid:

```bash
GET /api/v1/auth/password-reset/validate?token=your-reset-token
```

Example:
```bash
curl "http://localhost:8080/api/v1/auth/password-reset/validate?token=your-reset-token"
```

##### Confirm Password Reset

Submit the new password with the reset token:

```bash
POST /api/v1/auth/password-reset/confirm
Content-Type: application/json

{
  "token": "your-reset-token",
  "newPassword": "NewSecurePassword123!"
}
```

Example:
```bash
curl -X POST http://localhost:8080/api/v1/auth/password-reset/confirm \
  -H "Content-Type: application/json" \
  -d '{"token":"your-reset-token","newPassword":"NewSecurePassword123!"}'
```

#### Using JWT Token

Include the JWT token in the Authorization header for all authenticated requests:

```bash
Authorization: Bearer <your-jwt-token>
```

### Password Security

The application enforces strong password requirements and provides comprehensive password security features:

#### Password Requirements
- **Minimum length**: 8 characters
- **Maximum length**: 128 characters
- **Character types**: Must contain at least one:
  - Lowercase letter (a-z)
  - Uppercase letter (A-Z)
  - Digit (0-9)
  - Special character (!@#$%^&*()_+-=[]{}|;':"\\.,<>?/)
- **Restrictions**:
  - Cannot be common/weak passwords
  - Cannot contain more than 3 consecutive identical characters
  - Cannot contain sequential characters (like "1234" or "abcd")
  - Cannot reuse previous passwords (last 5 passwords by default)

#### Account Lockout
- **Failed attempts**: Account locks after 5 failed login attempts (configurable)
- **Lockout duration**: 30 minutes by default (configurable)
- **Automatic unlock**: Accounts unlock automatically after the lockout period
- **Reset on success**: Failed attempt counter resets on successful login

#### Password Reset
- **Token-based**: Secure token generation for password resets
- **Expiration**: Reset tokens expire after 24 hours (configurable)
- **Email delivery**: Tokens are sent via email (configurable email service)
- **One-time use**: Tokens are invalidated after successful password reset
- **Account unlock**: Password reset automatically unlocks locked accounts

### API Versioning

The API uses URL-based versioning to ensure backward compatibility. The current version is `v1` and all endpoints are prefixed with `/api/v1/`. This allows for future API evolution while maintaining support for existing clients.

- Current API version: **v1**
- Base URL pattern: `http://localhost:8080/api/v1/`

### Create Data

```bash
POST /api/v1/data
Content-Type: application/json

{
  "content": "Your data content",
  "tags": ["tag1", "tag2"]
}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X POST http://localhost:8080/api/v1/data \
  -H "Content-Type: application/json" \
  -d '{"content":"My data","tags":["important","work"]}'
```

### Get All Data

```bash
GET /api/v1/data
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" http://localhost:8080/api/v1/data
```

### Get Data by ID

```bash
GET /api/v1/data/{id}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" http://localhost:8080/api/v1/data/1
```

### Search Data by Tags

```bash
GET /api/v1/data/search?tags=tag1&tags=tag2
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" "http://localhost:8080/api/v1/data/search?tags=important"
```

### Update Data

```bash
PUT /api/v1/data/{id}
Content-Type: application/json

{
  "content": "Updated content",
  "tags": ["updated", "tags"]
}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X PUT http://localhost:8080/api/v1/data/1 \
  -H "Content-Type: application/json" \
  -d '{"content":"Updated data","tags":["updated"]}'
```

### Hide Data (Soft Delete)

```bash
DELETE /api/v1/data/{id}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X DELETE http://localhost:8080/api/v1/data/1
```

## JSON Schema & Quick Search

Categories can optionally define a JSON Schema. When a category has a schema, every data entry created or updated under that category is validated against it before being saved.

External schema references are not fetched over the network. Use local references within the schema instead.

### Defining a JSON Schema on a Category

Pass a `schema` field when creating a category via `POST /api/v1/categories`. It must be a valid [JSON Schema](https://json-schema.org/) document (Draft 2020-12):

```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X POST http://localhost:8080/api/v1/categories \
  -H "Content-Type: application/json" \
  -d '{
    "name": "orders",
    "schema": {
      "type": "object",
      "required": ["customerId", "status"],
      "properties": {
        "customerId": { "type": "string" },
        "status": { "type": "string" },
        "total": { "type": "number" }
      }
    }
  }'
```

- The `schema` field is **optional**. Categories without a schema behave exactly as before (no validation).
- If a schema is present, any `content` submitted to `POST /api/v1/data` or `PUT /api/v1/data/{id}` under that category must satisfy it, or the request is rejected with `400 Bad Request` and a message describing the violations.

### Enabling Quick Search in the Schema

A schema can also declare up to **10 quick-search fields** using the `x-quick-search` keyword (a vendor extension — validators ignore unknown keywords, so it never affects schema validation). Each entry is either:
- a plain [JSON Path](https://github.com/json-path/JsonPath) string (no label), or
- an object of the form `{"path": "<json path>", "label": "<label>"}`

```json
{
  "type": "object",
  "properties": {
    "customerId": { "type": "string" },
    "status": { "type": "string" },
    "total": { "type": "number" }
  },
  "x-quick-search": [
    { "path": "$.customerId", "label": "customer" },
    { "path": "$.status", "label": "status" },
    "$.total"
  ]
}
```

**Label rules:** a `label` must be a single word — letters, digits, and underscores only, starting with a letter or underscore (e.g. `status`, `order_id`). No spaces or punctuation are allowed, since labels are used as identifiers when querying (see below). Fields without a label are still stored but can't be referenced in quick-search filters.

Behind the scenes, each configured entry is assigned to one of 10 quick-search columns (in the order declared, capped at 10): the JSON Path is stored on the category, and whenever a data entry is created or updated, its value is resolved from that path and stored on the corresponding column of the entry itself for fast, indexed lookups — without needing to parse the full `content` JSON.

### Querying via Quick Search

Use `GET /api/v1/data/accessible/quick-search` to filter data within a single category by its quick-search labels, combining conditions with a small pseudo-SQL expression language:

- `label EQUALS "value"` — exact match
- `label IN ["value1", "value2", ...]` — match any of the given values
- Combine conditions with `AND` / `OR` (`AND` binds tighter than `OR`) and group with parentheses

```bash
curl -H "Authorization: Bearer <your-jwt-token>" -G http://localhost:8080/api/v1/data/accessible/quick-search \
  --data-urlencode "category=orders" \
  --data-urlencode 'filter=status IN ["shipped", "cancelled"] AND total EQUALS "42.5"'
```

```bash
curl -H "Authorization: Bearer <your-jwt-token>" -G http://localhost:8080/api/v1/data/accessible/quick-search \
  --data-urlencode "category=orders" \
  --data-urlencode 'filter=(status EQUALS "shipped" OR status EQUALS "delivered") AND customer EQUALS "acme"'
```

Notes:
- `category` must be the exact path of a category that has quick-search labels configured; the filter's labels are resolved against that category only.
- Label matching is case-insensitive.
- Results include data owned by you, shared with you, or in global categories — the same access rules as `/api/v1/data/accessible`.
- Referencing a label that isn't configured on the category, or a malformed filter, returns `400 Bad Request`.

## User Management API

**Note: All user management endpoints require admin privileges. Only users with `isAdmin=true` can access these endpoints.**

### Get All Users

```bash
GET /api/v1/users
```

Optional parameter: `includeInactive=true` to include deactivated users.

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" "http://localhost:8080/api/v1/users"
curl -H "Authorization: Bearer <your-jwt-token>" "http://localhost:8080/api/v1/users?includeInactive=true"
```

### Get User by ID

```bash
GET /api/users/{id}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" http://localhost:8080/api/users/1
```

### Get User by Username

```bash
GET /api/v1/users/username/{username}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" http://localhost:8080/api/v1/users/username/hiipa
```

### Create User

```bash
POST /api/v1/users
Content-Type: application/json

{
  "username": "newuser",
  "password": "password123",
  "email": "user@example.com",
  "isAdmin": false,
  "isActive": true
}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X POST http://localhost:8080/api/v1/users \
  -H "Content-Type: application/json" \
  -d '{"username":"newuser","password":"password123","email":"user@example.com","isAdmin":false}'
```

### Update User

```bash
PUT /api/v1/users/{id}
Content-Type: application/json

{
  "username": "updateduser",
  "password": "newpassword",
  "email": "updated@example.com",
  "isAdmin": true,
  "isActive": true
}
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X PUT http://localhost:8080/api/v1/users/1 \
  -H "Content-Type: application/json" \
  -d '{"username":"updateduser","email":"updated@example.com","isAdmin":true}'
```

### Delete User (Soft Delete)

```bash
DELETE /api/v1/users/{id}
```

This sets the user's `isActive` flag to `false` instead of permanently deleting the user.

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X DELETE http://localhost:8080/api/v1/users/1
```

### Activate User

```bash
PATCH /api/v1/users/{id}/activate
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X PATCH http://localhost:8080/api/v1/users/1/activate
```

### Deactivate User

```bash
PATCH /api/v1/users/{id}/deactivate
```

Example:
```bash
curl -H "Authorization: Bearer <your-jwt-token>" -X PATCH http://localhost:8080/api/v1/users/1/deactivate
```

## H2 Console

The H2 database console is available for development and testing:

- URL: `http://localhost:8080/h2-console`
- JDBC URL: `jdbc:h2:mem:hiipdb`
- Username: `sa`
- Password: (leave empty)

## Configuration

The application can be configured via `application.properties` or environment variables. The following properties support environment variable overrides:

### Database Configuration
- `HIIP_DATASOURCE_URL` - Database URL (default: `jdbc:h2:mem:hiipdb`)
- `HIIP_DATASOURCE_DRIVER` - Database driver (default: `org.h2.Driver`)
- `HIIP_DATASOURCE_USERNAME` - Database username (default: `sa`)
- `HIIP_DATASOURCE_PASSWORD` - Database password (default: empty)
- `HIIP_HIBERNATE_DIALECT` - Setting the Hibernate dialect (default: `org.hibernate.dialect.H2Dialect`)

### H2 Console
- `HIIP_H2_CONSOLE_ENABLED` - Enable/disable H2 console (default: `false` - disabled for security)

### Admin User
- `HIIP_ADMIN_USERNAME` - Admin username (default: `hiipa`)
- `HIIP_ADMIN_PASSWORD` - Admin password (default: `hiipa`)
- `HIIP_ADMIN_EMAIL` - Admin email (default: `admin@example.com`)
- `HIIP_ADMIN_RESET_ON_STARTUP` - Reset admin user credentials on every startup (default: `true`)

### JWT Configuration
- `HIIP_JWT_SECRET` - JWT signing secret key (**REQUIRED** - no default for security)
- `HIIP_JWT_EXPIRATION` - JWT token expiration time in milliseconds (default: `86400000` - 24 hours)
- `HIIP_JWT_REFRESH_EXPIRATION` - Refresh token expiration time in milliseconds (default: `604800000` - 7 days)

### Security Configuration
- `HIIP_MAX_FAILED_ATTEMPTS` - Maximum failed login attempts before account lockout (default: `5`)
- `HIIP_LOCKOUT_DURATION_MINUTES` - Account lockout duration in minutes (default: `30`)
- `HIIP_PASSWORD_HISTORY_COUNT` - Number of previous passwords to remember (default: `5`)
- `HIIP_PASSWORD_RESET_TOKEN_EXPIRATION_HOURS` - Password reset token expiration in hours (default: `24`)

### JWT Secret Generation

**Generate a secure JWT secret:**
```bash
# Generate a new JWT secret
./scripts/generate-jwt-secret.sh

# Use the generated secret
export HIIP_JWT_SECRET="your-generated-secret-here"
```

**⚠️ Security Note**: The JWT secret is now **required** and has no default value. You must generate and set a secure secret before starting the application.

## External Configuration

Spring Boot supports multiple ways to externalize configuration. Here are the recommended approaches for production deployments:

### 1. External application.properties File

Create an external configuration file outside your JAR to override default settings:

**Step 1**: Create a configuration file (e.g., `/etc/hiip/application.properties`):

```properties
# Production Database Configuration
spring.datasource.url=jdbc:postgresql://localhost:5432/hiipdb
spring.datasource.driver-class-name=org.postgresql.Driver
spring.datasource.username=hiip_user
spring.datasource.password=secure_password

# Disable H2 Console in production
spring.h2.console.enabled=false

# Admin User Configuration
hiip.admin.username=admin
hiip.admin.password=very-secure-admin-password
hiip.admin.email=admin@yourdomain.com
hiip.admin.reset-on-startup=false

# JWT Configuration - Use strong secrets in production
hiip.jwt.secret=your-very-long-and-secure-jwt-secret-key-here
hiip.jwt.expiration=3600000
hiip.jwt.refresh-expiration=604800000

# Security Configuration
hiip.security.max-failed-attempts=3
hiip.security.lockout-duration-minutes=60
hiip.security.password-history-count=10

# Server Configuration
server.port=8080
server.servlet.context-path=/api

# Logging Configuration
logging.level.com.hiip=INFO
logging.file.name=/var/log/hiip/application.log
```

**Step 2**: Run the application with the external configuration:

```bash
# Method 1: Using --spring.config.location
java -jar data-storage-1.0.0.jar --spring.config.location=/etc/hiip/application.properties

# Method 2: Using --spring.config.additional-location (combines with internal config)
java -jar data-storage-1.0.0.jar --spring.config.additional-location=/etc/hiip/

# Method 3: Using spring.config.name for different config file names
java -jar data-storage-1.0.0.jar --spring.config.name=hiip-prod --spring.config.location=/etc/hiip/
```

### 2. Configuration Directory Structure

For more complex deployments, organize configuration files by environment:

```
/etc/hiip/
├── application.properties              # Common configuration
├── application-development.properties  # Development overrides
├── application-staging.properties      # Staging overrides
├── application-production.properties   # Production overrides
└── logback-spring.xml                 # Custom logging configuration
```

**Example application-production.properties**:
```properties
# Production-specific settings
spring.datasource.url=jdbc:postgresql://prod-db:5432/hiip
spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=false

# Security settings
hiip.admin.reset-on-startup=false
hiip.security.max-failed-attempts=3
hiip.security.lockout-duration-minutes=120

# Performance settings
spring.jpa.properties.hibernate.jdbc.batch_size=20
spring.jpa.properties.hibernate.order_inserts=true
spring.jpa.properties.hibernate.order_updates=true

# Monitoring
management.endpoints.web.exposure.include=health,info,metrics
management.endpoint.health.show-details=never
```

**Run with profile**:
```bash
java -jar data-storage-1.0.0.jar \
  --spring.profiles.active=production \
  --spring.config.location=/etc/hiip/
```

### 3. Environment Variables Only

For containerized deployments, use environment variables:

```bash
# Docker/Podman example
docker run -d \
  -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/hiip \
  -e SPRING_DATASOURCE_USERNAME=hiip_user \
  -e SPRING_DATASOURCE_PASSWORD=secure_password \
  -e HIIP_JWT_SECRET=your-jwt-secret \
  -e HIIP_ADMIN_USERNAME=admin \
  -e HIIP_ADMIN_PASSWORD=admin-password \
  -e SPRING_PROFILES_ACTIVE=production \
  hiip:latest
```

### 4. Configuration Precedence

Spring Boot follows this configuration precedence (highest to lowest):

1. Command line arguments (`--server.port=9000`)
2. Environment variables (`SERVER_PORT=9000`)
3. External application.properties (`--spring.config.location`)
4. Profile-specific properties (`application-{profile}.properties`)
5. Internal application.properties (in JAR)

### 5. Configuration Validation

**Verify your configuration**:
```bash
# Check which configuration files are loaded
java -jar data-storage-1.0.0.jar --debug

# Test with dry-run (validate configuration without starting)
java -jar data-storage-1.0.0.jar --spring.main.web-application-type=none

# View effective configuration
java -jar data-storage-1.0.0.jar --spring.output.ansi.enabled=always
```

### 6. Systemd Service Example

For Linux deployments with systemd:

**/etc/systemd/system/hiip.service**:
```ini
[Unit]
Description=HIIP Data Storage Service
After=network.target

[Service]
Type=simple
User=hiip
Group=hiip
WorkingDirectory=/opt/hiip
ExecStart=/usr/bin/java -jar /opt/hiip/data-storage-1.0.0.jar --spring.config.location=/etc/hiip/application.properties
Environment=HIIP_JWT_SECRET_FILE=/etc/hiip/jwt.secret
Restart=always
RestartSec=10

# Security settings
NoNewPrivileges=true
PrivateTmp=true
ProtectSystem=strict
ProtectHome=true
ReadWritePaths=/var/log/hiip

[Install]
WantedBy=multi-user.target
```

**Commands**:
```bash
# Enable and start service
sudo systemctl enable hiip
sudo systemctl start hiip

# Check status
sudo systemctl status hiip

# View logs
sudo journalctl -u hiip -f
```

### Example with Environment Variables

```bash
# Generate JWT secret first
./scripts/generate-jwt-secret.sh

# Set environment variables
export HIIP_ADMIN_USERNAME=myadmin
export HIIP_ADMIN_PASSWORD=mysecretpassword
export HIIP_ADMIN_RESET_ON_STARTUP=false
export HIIP_H2_CONSOLE_ENABLED=true  # Enable for development
export HIIP_JWT_SECRET="your-generated-secret-from-script"
export HIIP_JWT_EXPIRATION=3600000

# Start application
java -jar target/data-storage-1.0.0.jar
```

## Container Deployment

A `Containerfile` is provided for containerized deployment using Podman or Docker.

### Building the Container Image

```bash
# Build the application first
mvn clean package

# Build the container image
podman build -t hiip .
```

### Running with Podman/Docker

```bash
# Generate JWT secret first
JWT_SECRET=$(./scripts/generate-jwt-secret.sh | grep "HIIP_JWT_SECRET=" | cut -d'=' -f2)

# Run with minimal configuration
podman run -p 8080:8080 \
  -e HIIP_JWT_SECRET="$JWT_SECRET" \
  hiip

# Run with custom environment variables
podman run -p 8080:8080 \
  -e HIIP_ADMIN_USERNAME=myadmin \
  -e HIIP_ADMIN_PASSWORD=mysecretpassword \
  -e HIIP_ADMIN_RESET_ON_STARTUP=false \
  -e HIIP_H2_CONSOLE_ENABLED=false \
  -e HIIP_JWT_SECRET="$JWT_SECRET" \
  hiip

# Alternative: Auto-generate JWT secret on startup (NOT recommended for production)
podman run -p 8080:8080 \
  -e GENERATE_JWT_SECRET_ON_START=true \
  hiip
```

### Startup Script Options

The container includes a startup script with several options:

```bash
# Normal startup (requires HIIP_JWT_SECRET to be set)
./scripts/start.sh

# Generate a new JWT secret
./scripts/start.sh generate-secret

# Validate existing JWT secret
./scripts/start.sh validate-secret

# Show help
./scripts/start.sh help
```

## Technical Details

- **Framework**: Spring Boot 4.2.1
- **Database**: H2 (in-memory)
- **Security**: Spring Security with HTTP Basic Authentication
- **ORM**: Hibernate/JPA
- **Build Tool**: Maven

## License

Licensed under the Apache License, Version 2.0.

