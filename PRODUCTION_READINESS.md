# Production readiness tracker

This checklist is intentionally conservative. A successful build does not make the application production-ready. The application features are to remain unchanged: resume analysis, tailored resume export, and the live voice interview labelled **Personalized AI Mock Interview**.

## Implemented on this branch

- [x] Environment-driven database/JWT/provider configuration; non-secret environment templates; local secrets excluded from Git.
- [x] Safer JPA defaults, CORS allowlist, bounded multipart upload, safer JWT logging, and restricted Actuator health endpoints.
- [x] Resume ownership enforcement for upload/list/read/extract/delete, analysis history, AI analysis, tailoring, and personalized live-interview endpoints. User identity is derived from the authenticated token.
- [x] PDF upload validation: 5 MB cap, PDF signature and PDFBox parsing, encrypted/empty/oversized-document rejection, UUID storage names, private storage path, and cleanup on persistence failure.
- [x] Per-user/per-IP rate limits for login, registration, uploads, and paid AI operations. These are bounded in-memory controls for a single backend instance.
- [x] Flyway migration framework and initial schema migration; CI starts with a fresh MySQL database and Hibernate validates the schema.
- [x] Gemini provider timeouts and transient-only retry; backend-to-AI HTTP timeouts; bounded AI request sizes and history; AI concurrency semaphore and health endpoint.
- [x] Frontend typecheck/build, backend tests against ephemeral MySQL, AI-service tests, Python compilation, Docker Compose validation, and production container image builds in CI.
- [x] CodeQL analysis workflow for Java, TypeScript, and Python. For this private repository, CodeQL SARIF is retained as a workflow artifact because GitHub code scanning upload is not enabled for this repository plan/configuration.
- [x] Dependabot weekly dependency update configuration.
- [x] Dockerfiles for frontend/backend/AI service, private Compose network and persistent volumes, Caddy HTTPS edge routing, health checks, and non-root application containers.
- [x] The separate text-only interview page was removed; the live voice interview remains and is labelled **Personalized AI Mock Interview**.

## Release blockers — require deployment-owner action or additional verification

- [ ] **Secrets and historical personal data:** The repository is now private, but previous commits may still contain credentials and personal resume PDFs. Rotate any real credentials that were ever committed. Remove personal data from Git history if required, after a verified backup and coordination. No history rewrite or force-push is performed without explicit approval. GitHub notes that rotation is the first step for exposed credentials and that history rewrites can affect clones, forks, pull requests, and commit IDs.
- [ ] **Authorization integration coverage:** Current HTTP-level tests cover unauthenticated extraction, foreign-user extract/delete, and cross-user listing. Add full HTTP-level tests proving user A cannot read, analyze, tailor, or interview using user B's resume.
- [ ] **Upload threat model:** Add malware scanning appropriate to the deployment, PDF parser/resource-exhaustion tests, and operational quotas. Current PDF validation is not malware scanning.
- [ ] **Private durable storage:** Provision a private persistent volume or private object storage; verify least-privilege permissions, backup coverage, retention, and account-deletion behavior.
- [ ] **Database migration rehearsal:** Back up the real database, compare its schema with V1 and entity mappings, rehearse Flyway baseline/validation on a restored staging copy, and create forward-only migrations for differences. Never point this branch at the live database before rehearsal.
- [ ] **Rate limits at scale:** Move counters to Redis or another shared store before running multiple backend instances. Configure trusted-proxy IP handling and broader abuse controls, including account verification/lockout and global AI cost budgets.
- [ ] **AI provider controls:** Confirm the Gemini model identifiers, quotas, billing limits, and account-level budget alerts. Add provider usage/cost accounting and verify fallback behavior under real provider failures.
- [ ] **Privacy review:** Confirm browser speech-recognition provider audio handling, explain it in a consent notice, and verify that no audio/video recording is persisted. Publish retention and account-deletion policies.
- [ ] **Operations:** Configure production secret management, HTTPS domain/DNS, encrypted off-host backups and restore drills, monitoring/error tracking, alerting, log redaction, container/host resource limits, and a tested rollback plan.
- [ ] **Dependency security:** Run current npm, Maven, and Python vulnerability audits; resolve actionable advisories and make the audit checks part of CI. Dependabot update PRs alone do not prove dependencies are vulnerability-free.
- [ ] **Staging end-to-end verification:** Test registration/login, PDF upload validation, resume analysis, tailored resume/export, live voice interview, typed fallback, follow-up questions, feedback, logout, persistence after restart, HTTPS, and cross-user authorization using production-like infrastructure.

## Release gate

Do not deploy this branch as a production release until every blocker is closed or formally accepted, CI and CodeQL analysis complete successfully, the staging end-to-end suite passes, and credential rotation/history exposure decisions are documented. The current Compose setup is a single-host deployment scaffold, not a high-availability platform.
