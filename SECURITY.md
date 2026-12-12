# Security and production deployment

## Required before a public launch

- Store database credentials, JWT signing keys, and AI provider keys only in the deployment secret manager/environment.
- Rotate any credential that has ever been committed to Git. Removing a file in a later commit does not remove it from Git history.
- Rewrite repository history to purge committed personal resumes and other private uploads, then coordinate a force-push with collaborators.
- Keep user-uploaded resumes outside the source repository and outside the public web root. Use private object storage or a private persistent volume with authorization checks.
- Enforce resume ownership on every read, analysis, interview, tailoring, and delete operation. Never trust a client-supplied user ID or resume ID as authorization.
- Validate upload size, PDF signature/content, and generated storage names. Do not use the original filename as a filesystem path.
- Configure CORS with exact production frontend origins; do not use wildcard origins with credentials.
- Use HTTPS for every public endpoint.
- Return the same generic authentication error for unknown accounts and incorrect passwords to reduce account enumeration.
- Apply database schema migrations through Flyway and keep Hibernate schema mode at `validate` in production. Back up and rehearse the baseline against an existing database before connecting it; never assume the initial migration matches an undocumented live schema.
- AI analysis, interview generation/follow-up/feedback, and resume tailoring have a configurable per-user rate limit (`AI_REQUESTS_PER_MINUTE`, default 20). Login (`LOGIN_REQUESTS_PER_MINUTE`, default 10) and registration (`REGISTER_REQUESTS_PER_MINUTE`, default 5) are limited by socket peer IP; resume uploads (`RESUME_UPLOADS_PER_MINUTE`, default 10) are limited per authenticated user. These in-memory limits are per backend instance; use a shared store such as Redis before running multiple instances. Login/register limits deliberately ignore forwarded-IP headers; configure trusted-proxy handling at the edge if the application sits behind a reverse proxy, otherwise all clients may share the proxy peer address.
- Configure request timeouts and bounded retries for AI-provider calls.
- Configure backups, restore tests, monitoring, structured logs, and alerting. Never log passwords, JWTs, resume contents, or provider keys.
- Publish a privacy notice and retention/deletion policy for resumes, transcripts, and AI-provider processing.

## Environment configuration

Copy the relevant `.env.example` values into your deployment platform's secret/configuration settings. The examples contain placeholders only. Do not commit populated environment files.

The backend now requires `JWT_SECRET` at startup. Generate a unique high-entropy secret (at least 32 random bytes) and rotate it if exposed. Set `CORS_ALLOWED_ORIGINS` to a comma-separated list of exact trusted frontend origins.

## Incident response

If a credential or personal document was committed:
1. Revoke/rotate the credential immediately.
2. Remove the sensitive file from the current tree.
3. Purge it from all Git history and repository caches where possible.
4. Review access/audit logs and notify affected people if required.
5. Verify the old credential no longer works.
