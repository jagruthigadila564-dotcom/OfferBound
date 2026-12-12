# OfferBound

**AI-powered resume analysis and personalized live mock interviews**

OfferBound helps students and job seekers prepare for opportunities by comparing a resume with a target job description, identifying skill gaps, generating a tailored resume, and conducting a live AI mock interview.

## Current capabilities

- Resume upload and PDF text extraction
- Resume-to-job-description analysis
- ATS compatibility score, matched skills, and missing skills
- AI-generated resume strengths, weaknesses, and improvement suggestions
- Tailored resume content and PDF export
- **Personalized AI Mock Interview** — live voice-based questions based on the uploaded resume and job description, follow-up questions, typed-answer fallback, and interview feedback
- Optional in-browser camera preview; webcam video is not recorded or uploaded by OfferBound

## Architecture

```text
React + TypeScript (Vite)
        |
        v
Spring Boot API ---- MySQL
        |
        v
FastAPI AI service ---- Gemini API
```

## Technology

- Frontend: React, TypeScript, Vite, Tailwind CSS
- Backend: Java 17, Spring Boot, Spring Security, JWT, Spring Data JPA
- Database: MySQL
- AI service: Python, FastAPI, Google Gemini
- PDF processing: Apache PDFBox

## Local development

### Prerequisites

- Node.js 22+
- Java 17+
- Python 3.12+
- MySQL 8+

### 1. Clone

```bash
git clone https://github.com/jagruthigadila564-dotcom/OfferBound.git
cd OfferBound
```

### 2. Configure environment

Copy the example environment files and supply local values through your shell or a local, untracked environment manager:

- `Frontend/.env.example` → `Frontend/.env`
- `backend/.env.example` → your backend environment
- `ai-service/.env.example` → `ai-service/.env`

Never commit populated `.env` files. Use unique secrets in every deployed environment.

### 3. Start MySQL

Create a database named `offerbound` and configure `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD`.

### 4. Start the backend

```bash
cd backend
./mvnw spring-boot:run
```

On Windows, use `mvnw.cmd spring-boot:run`.

### 5. Start the AI service

```bash
cd ai-service
python -m venv .venv
# Activate .venv, then:
pip install -r requirements.txt
uvicorn app:app --host 127.0.0.1 --port 8000
```

Set `GEMINI_API_KEY` before starting the service.

### 6. Start the frontend

```bash
cd Frontend
npm ci
npm run dev
```

Set `VITE_API_URL` to the Spring Boot API base URL.

## Free showcase deployment

For a step-by-step guide to deploying the full application on an Oracle Cloud Always Free ARM VM with Docker Compose and a free DuckDNS HTTPS hostname, see [the free showcase deployment guide](docs/deployment/oracle-cloud-free-tier.md). It includes account setup, networking, SSH, private-repository access, environment secrets, deployment, feature verification, and cost/safety checks. This is a showcase setup, not production approval.

## Single-host container deployment

A Docker Compose deployment scaffold is included for a single Linux host:

1. Point the domain's DNS A/AAAA records at the host and allow inbound TCP ports 80 and 443 (plus UDP 443 for HTTP/3).
2. Install Docker Engine and the Docker Compose plugin.
3. Copy `.env.production.example` to `.env` and replace every placeholder with unique, high-entropy production values. Generate `JWT_SECRET` from at least 32 random bytes. Keep this file out of Git and restrict its permissions (for example, `chmod 600 .env`).
4. Review the database migration against a backup/copy of any existing database before first launch. Do not attach an existing production database without a rehearsed Flyway baseline.
5. Build and start the stack with `docker compose up -d --build`; Caddy obtains and renews HTTPS certificates automatically once DNS and ports are correct.
6. Check `docker compose ps` and `docker compose logs --tail=100 backend ai-service caddy`.

The database, AI service, backend, and frontend are not published directly to the host; only Caddy exposes HTTP(S). MySQL data and private resume uploads use named persistent volumes. This is a single-instance starter deployment, not a substitute for managed secrets, off-host encrypted backups and restore drills, shared rate limiting, monitoring, malware scanning, or a tested disaster-recovery plan. Do not use it as a production release until the remaining items in [PRODUCTION_READINESS.md](PRODUCTION_READINESS.md) are closed.

## Validation

```bash
# Frontend
cd Frontend
npm ci
npm run typecheck
npm run build

# Backend
cd ../backend
./mvnw test

# AI service syntax
cd ../ai-service
python -m compileall -q .
```

GitHub Actions runs these checks on pushes to feature branches and on pull requests to `main`.

## Security and deployment

Read [SECURITY.md](SECURITY.md) and [PRODUCTION_READINESS.md](PRODUCTION_READINESS.md) before deploying. Production deployment is not approved until the remaining authorization, upload-storage, migration, rate-limit, and secret-history items are completed and verified.

## Project status

Active development. The `feature/production-readiness` branch contains initial hardening work; it is not yet a production release.
