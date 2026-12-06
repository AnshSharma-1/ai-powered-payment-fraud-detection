# Security patch notes

1. JWT key is decoded and validated at startup (minimum 256 bits); expiration must be positive.
2. Passwords are limited to 72 UTF-8 bytes to avoid BCrypt truncation ambiguity.
3. SQL statement/bind logging and show-sql are disabled by default.
4. Login is limited to 10 requests/IP/minute and registration to 5 requests/IP/minute. This in-memory limiter is per application instance; use a shared gateway/store for multi-instance deployments and configure trusted proxy IP handling before deployment.
5. The AI `/predict` endpoint now requires `X-AI-API-Key`; Spring Boot sends it from `FRAUD_AI_API_KEY`. Set the same secret in both processes. Keep `/health` unauthenticated for health checks.

## Configuration required

Generate a fresh Base64 JWT key from 32 random bytes and a separate long random AI API key. Put them in the ignored `.env` file for Spring Boot. For the Python process, set `FRAUD_AI_API_KEY` in the shell before starting Uvicorn (or configure it in your process manager). Never commit `.env`. Rotate any credentials previously shown in screenshots.

## Important deployment note

The rate limiter is intentionally lightweight and local-process only; it is suitable for this single-instance development project, not a substitute for distributed rate limiting at a public production edge. Keep FastAPI bound to localhost/private networking or put it behind a trusted gateway.
