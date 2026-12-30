

# SpendWise — Development Changelog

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
