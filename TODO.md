
# HIIP – Demo Deployment TODO

## P0 – Security blockers

- [ ] Remove hardcoded JWT secret from `application.properties` and `.env.example`.
- [ ] Require a valid JWT secret at startup.
- [ ] Remove default administrator credentials.
- [ ] Require secure administrator credentials during initial provisioning.
- [ ] Disable administrator password reset on startup by default.
- [ ] Refactor `DataLoader` to update the existing administrator instead of deleting and recreating it.
- [ ] Change Spring Security configuration to fail-closed (`denyAll`).
- [ ] Explicitly protect category endpoints and other authenticated API endpoints.
- [ ] Disable H2 console in production.
- [ ] Disable password-reset endpoints until proper email delivery is implemented.
- [ ] Upgrade Spring Boot to a supported version.
- [ ] Scan dependencies for known security vulnerabilities.

## P1 – Authentication and authorization

- [ ] Implement refresh token rotation and revoke previously used refresh tokens.
- [ ] Revoke associated refresh tokens on logout.
- [ ] Ensure revoked tokens cannot be used to refresh authentication.
- [ ] Ensure deactivated users cannot authenticate or refresh tokens.
- [ ] Invalidate existing tokens after password changes or resets.
- [ ] Reduce access token validity to 15–60 minutes.
- [ ] Restrict CORS to explicitly configured frontend origins.
- [ ] Implement request-size limits.
- [ ] Implement rate limiting, particularly for authentication endpoints.

## P1 – Deployment and infrastructure

- [ ] Create a dedicated production configuration profile.
- [ ] Create a separate production Docker Compose configuration.
- [ ] Include only HIIP and PostgreSQL in the production stack.
- [ ] Configure persistent database storage.
- [ ] Generate deployment-specific secrets and database credentials.
- [ ] Run HIIP as an unprivileged user.
- [ ] Ensure database ports are not publicly exposed.
- [ ] Configure Caddy or another HTTPS reverse proxy.
- [ ] Configure DNS and automatic TLS certificate renewal.
- [ ] Verify public connectivity and potential Starlink CGNAT limitations.
- [ ] Isolate the deployment from personal NAS and archive infrastructure.
- [ ] Configure automated database backups and verify restoration.
- [ ] Verify container base image availability and health-check functionality.

## P1 – Security and deployment tests

- [ ] Verify anonymous requests cannot access protected endpoints.
- [ ] Verify regular users cannot access administrator endpoints.
- [ ] Verify users cannot access, modify or delete other users' private data.
- [ ] Verify category ownership and sharing permissions.
- [ ] Verify search and quick-search endpoints respect access permissions.
- [ ] Verify revoked and expired access tokens are rejected.
- [ ] Verify refresh token rotation and revocation.
- [ ] Verify deactivated users cannot access the API.
- [ ] Verify JSON Schema validation rejects invalid content.
- [ ] Verify data survives application and container restarts.
- [ ] Verify administrator identity and data ownership survive restarts.
- [ ] Verify HTTPS and CORS functionality from an external frontend.
- [ ] Run the complete Maven test suite.

## P2 – AI-assisted application development

- [ ] Create `llms.txt`.
- [ ] Create `AI-INTEGRATION.md`.
- [ ] Document authentication and token refresh workflows.
- [ ] Document category creation and sharing.
- [ ] Document JSON Schema definition and validation.
- [ ] Document CRUD operations.
- [ ] Document tag-based search and quick-search expressions.
- [ ] Document API error responses and error handling.
- [ ] Provide complete application integration examples.
- [ ] Explicitly instruct AI agents never to embed administrator credentials or backend secrets in frontend code.
- [ ] Verify OpenAPI documentation matches the actual implementation.
- [ ] Correct outdated and contradictory README sections.

## P3 – Future improvements

- [ ] Implement production-ready password-reset email delivery.
- [ ] Introduce versioned database migrations using Flyway or Liquibase.
- [ ] Extend automated security integration tests.
- [ ] Configure CI/CD and automated dependency scanning.
- [ ] Consider implementing a HIIP MCP server.

## First demo acceptance criteria

- [ ] HIIP is accessible through a public HTTPS endpoint.
- [ ] Only intended services are publicly accessible.
- [ ] No default credentials or publicly known secrets are in use.
- [ ] JB has a dedicated non-administrator account.
- [ ] JB's application can authenticate, store, retrieve, update, search and delete data.
- [ ] Data persists across restarts.
- [ ] User isolation and category permissions are verified.
- [ ] Database backups are operational.

**Goal:** Deliver a secure, lightweight, self-hosted backend that allows developers to concentrate on application development rather than backend infrastructure.
