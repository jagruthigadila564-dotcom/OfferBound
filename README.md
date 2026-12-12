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
