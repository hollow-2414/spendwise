# SpendWise — Development Changelog


# SpendWise — Development Changelog

This changelog records major implementation milestones and development progress.

## 2026-12-28 — Expense Service & Error Handling

### Expense Service
- Implemented core expense management operations:
    - Create expense
    - Retrieve expense by ID
    - List expenses
    - Update expense
    - Delete expense
- Added request validation and service-level handling for invalid expense data.
- Implemented expense ownership enforcement using the authenticated user's identity.
- Restricted individual expense operations to records belonging to the requesting user.

### Identity Service
- Added centralized exception handling for authentication and registration errors.
- Implemented consistent HTTP responses for common failures, including:
    - Invalid credentials
    - Duplicate user registration
    - Invalid request data
    - Unexpected server errors

### Configuration
- Kept JWT secrets externalized through environment-based configuration.
- Configured local PostgreSQL connections for development.

---

## 2026-12-29 — Identity & Authentication Foundation

### Authentication
- Implemented user registration and login.
- Added email normalization and duplicate-email checks.
- Secured stored passwords using BCrypt password hashing.
- Implemented HS256-signed JWT access token issuance.
- Configured stateless authentication for protected endpoints.

### Refresh Token Security
- Implemented opaque refresh tokens.
- Stored refresh token hashes rather than raw token values in the database.
- Added refresh token rotation.
- Implemented refresh token expiry and revocation.
- Added token-family tracking to support session-level revocation.
- Implemented refresh token reuse detection and family revocation.
- Added logout functionality to revoke the associated refresh session.

### Security Design
- Separated short-lived access-token authentication from refresh-token session management.
- Used database-backed refresh token state to support rotation, revocation, and reuse detection.
- Established the Identity Service authentication foundation for protected Expense Service APIs.

### Follow-up Work
- Rate limiting and additional authentication security hardening.
- Dedicated authentication and refresh-token regression testing.
- Further security and integration verification.

---

## 2026-12-30 — Authentication Security Improvements

### Implemented
- Added rate limiting for the login endpoint to reduce brute-force attempts.
- Added rate limiting for the refresh-token endpoint to restrict excessive refresh requests.
- Integrated both rate-limit filters into the Spring Security filter chain.
- Used endpoint-specific filtering so login and refresh limits operate independently.

### Security Design
- Login rate limit: 5 attempts per IP within a 60-second window.
- Refresh rate limit: 10 attempts per IP within a 60-second window.
- Excess requests receive HTTP 429 Too Many Requests.
- Rate limiting currently uses an in-memory counter and is suitable for a single service instance.

### Concepts Learned
- How Spring Security's filter chain processes incoming HTTP requests.
- How `OncePerRequestFilter` works.
- How `addFilterBefore()` registers a custom filter relative to an existing security filter.
- How `FilterChain.doFilter()` continues request processing.
- How filters can inspect request paths and HTTP methods to apply endpoint-specific logic.

### Next Steps
- Complete filter registration hardening.
- Perform comprehensive authentication and security testing.
- Continue Expense Service and API security improvements.
